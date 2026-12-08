package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.dto.BookingRequestDTO;
import com.cinema.movieticket.entity.*;
import com.cinema.movieticket.repository.*;
import com.cinema.movieticket.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final ShowtimeRepository showtimeRepository;
    private final SeatRepository seatRepository;
    private final UserRepository userRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final FoodBeverageRepository foodBeverageRepository;

    @Override
    @Transactional
    public Booking createBooking(BookingRequestDTO requestDTO, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
                
        Showtime showtime = showtimeRepository.findById(requestDTO.getShowtimeId())
                .orElseThrow(() -> new IllegalArgumentException("Showtime not found"));

        if (!"OPEN".equals(showtime.getStatus())) {
            throw new IllegalStateException("Showtime is not open for booking");
        }

        // Create initial booking
        Booking booking = new Booking();
        booking.setUser(user);
        booking.setShowtime(showtime);
        booking.setStatus("PENDING");
        booking.setBookingTime(LocalDateTime.now());
        
        // Use a temporary unique code, can be updated later when confirmed
        booking.setTicketCode(UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        
        booking = bookingRepository.save(booking);

        BigDecimal totalPrice = BigDecimal.ZERO;
        List<BookingSeat> bookingSeats = new ArrayList<>();

        for (Long seatId : requestDTO.getSeatIds()) {
            Seat seat = seatRepository.findById(seatId)
                    .orElseThrow(() -> new IllegalArgumentException("Seat not found: " + seatId));
            
            // Validate seat belongs to theater
            if (!seat.getTheater().getId().equals(showtime.getTheater().getId())) {
                throw new IllegalArgumentException("Seat does not belong to the theater of this showtime");
            }

            BookingSeat bookingSeat = new BookingSeat();
            bookingSeat.setBooking(booking);
            bookingSeat.setShowtime(showtime);
            bookingSeat.setSeat(seat);
            
            // Calculate price based on seat type (e.g. VIP is more expensive)
            BigDecimal seatPrice = showtime.getPrice();
            if ("VIP".equals(seat.getType())) {
                seatPrice = seatPrice.multiply(new BigDecimal("1.5"));
            } else if ("COUPLE".equals(seat.getType())) {
                seatPrice = seatPrice.multiply(new BigDecimal("2.0"));
            }
            bookingSeat.setPrice(seatPrice);
            
            totalPrice = totalPrice.add(seatPrice);
            bookingSeats.add(bookingSeat);
        }

        booking.setTotalPrice(totalPrice);

        try {
            bookingSeatRepository.saveAll(bookingSeats);
        } catch (DataIntegrityViolationException ex) {
            // This catches the unique constraint violation on (showtime_id, seat_id)
            throw new IllegalStateException("One or more selected seats have already been booked. Please choose other seats.", ex);
        }

        return bookingRepository.save(booking);
    }

    @Override
    @Transactional
    public Booking updateBookingSeats(Long bookingId, List<Long> seatIds) {
        Booking booking = findById(bookingId);
        if (!"PENDING".equals(booking.getStatus())) {
            throw new IllegalStateException("Only pending bookings can be edited");
        }
        
        // Delete old seats for this booking
        bookingSeatRepository.deleteByBookingId(bookingId);
        
        BigDecimal totalPrice = BigDecimal.ZERO;
        List<BookingSeat> bookingSeats = new ArrayList<>();
        Showtime showtime = booking.getShowtime();

        for (Long seatId : seatIds) {
            Seat seat = seatRepository.findById(seatId)
                    .orElseThrow(() -> new IllegalArgumentException("Seat not found: " + seatId));
            
            if (!seat.getTheater().getId().equals(showtime.getTheater().getId())) {
                throw new IllegalArgumentException("Seat does not belong to the theater of this showtime");
            }

            BookingSeat bookingSeat = new BookingSeat();
            bookingSeat.setBooking(booking);
            bookingSeat.setShowtime(showtime);
            bookingSeat.setSeat(seat);
            
            BigDecimal seatPrice = showtime.getPrice();
            if ("VIP".equals(seat.getType())) {
                seatPrice = seatPrice.multiply(new BigDecimal("1.5"));
            } else if ("COUPLE".equals(seat.getType())) {
                seatPrice = seatPrice.multiply(new BigDecimal("2.0"));
            }
            bookingSeat.setPrice(seatPrice);
            
            totalPrice = totalPrice.add(seatPrice);
            bookingSeats.add(bookingSeat);
        }

        try {
            bookingSeatRepository.saveAll(bookingSeats);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("One or more selected seats have already been booked. Please choose other seats.", ex);
        }

        // Preserve food totals
        List<BookingFood> foods = bookingFoodRepository.findByBookingId(bookingId);
        BigDecimal foodsTotal = foods.stream()
                .map(bf -> bf.getPrice().multiply(new BigDecimal(bf.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        booking.setTotalPrice(totalPrice.add(foodsTotal));
        return bookingRepository.save(booking);
    }

    @Override
    @Transactional
    public void saveFoodSelection(Long bookingId, List<Long> foodIds, List<Integer> quantities) {
        Booking booking = findById(bookingId);
        if (!"PENDING".equals(booking.getStatus())) {
            throw new IllegalStateException("Food selection can only be modified for pending bookings");
        }
        
        // Clear previous food items
        bookingFoodRepository.deleteByBookingId(bookingId);
        
        // Calculate base seat total
        List<BookingSeat> seats = bookingSeatRepository.findByBookingId(bookingId);
        BigDecimal seatsTotal = seats.stream()
                .map(BookingSeat::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
                
        BigDecimal foodsTotal = BigDecimal.ZERO;
        
        if (foodIds != null && quantities != null) {
            for (int i = 0; i < foodIds.size(); i++) {
                Long foodId = foodIds.get(i);
                Integer quantity = quantities.get(i);
                
                if (quantity != null && quantity > 0) {
                    FoodBeverage food = foodBeverageRepository.findById(foodId)
                            .orElseThrow(() -> new IllegalArgumentException("Food item not found"));
                            
                    BookingFood bf = new BookingFood();
                    bf.setBooking(booking);
                    bf.setFoodBeverage(food);
                    bf.setQuantity(quantity);
                    bf.setPrice(food.getPrice());
                    
                    bookingFoodRepository.save(bf);
                    
                    BigDecimal foodCost = food.getPrice().multiply(new BigDecimal(quantity));
                    foodsTotal = foodsTotal.add(foodCost);
                }
            }
        }
        
        booking.setTotalPrice(seatsTotal.add(foodsTotal));
        bookingRepository.save(booking);
    }

    @Override
    public Booking findById(Long id) {
        return bookingRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Booking not found"));
    }

    @Override
    public Booking findByTicketCode(String ticketCode) {
        return bookingRepository.findByTicketCode(ticketCode).orElseThrow(() -> new IllegalArgumentException("Invalid ticket code"));
    }

    @Override
    @Transactional
    public void submitPayment(Long bookingId, String paymentNote, String username) {
        Booking booking = findById(bookingId);
        if (!booking.getUser().getUsername().equals(username)) {
            throw new SecurityException("Unauthorized access to this booking");
        }
        if (!"PENDING".equals(booking.getStatus())) {
            throw new IllegalStateException("Booking is not in PENDING status");
        }
        
        booking.setPaymentNote(paymentNote);
        booking.setPaidAt(LocalDateTime.now());
        booking.setStatus("AWAITING_CONFIRM");
        bookingRepository.save(booking);
    }

    @Override
    public Page<Booking> getBookingsByUser(String username, String status, Pageable pageable) {
        User user = userRepository.findByUsername(username).orElseThrow();
        if (status == null || status.isEmpty()) {
            return bookingRepository.findByUserId(user.getId(), pageable);
        }
        return bookingRepository.findByUserIdAndStatus(user.getId(), status, pageable);
    }

    @Override
    @Transactional
    public void cancelBooking(Long bookingId, String username) {
        Booking booking = findById(bookingId);
        if (!booking.getUser().getUsername().equals(username)) {
            throw new SecurityException("Unauthorized access");
        }
        
        if ("CANCELLED".equals(booking.getStatus())) {
            throw new IllegalStateException("Booking is already cancelled");
        }

        // Check time constraint: cannot cancel if showtime is < 2 hours away
        if (LocalDateTime.now().plusHours(2).isAfter(booking.getShowtime().getStartTime())) {
            throw new IllegalStateException("Cannot cancel ticket less than 2 hours before showtime");
        }

        booking.setStatus("CANCELLED");
        bookingRepository.save(booking);
        
        // Release seats
        bookingSeatRepository.deleteByBookingId(bookingId);
    }

    // --- Staff/Admin methods ---

    @Override
    public Page<Booking> findAll(Pageable pageable) {
        return bookingRepository.findAll(pageable);
    }

    @Override
    public Page<Booking> findByStatus(String status, Pageable pageable) {
        Specification<Booking> spec = (root, query, cb) -> cb.equal(root.get("status"), status);
        return bookingRepository.findAll(spec, pageable);
    }

    @Override
    @Transactional
    public void approvePayment(Long bookingId, boolean approved, String staffUsername) {
        Booking booking = findById(bookingId);
        if (!"AWAITING_CONFIRM".equals(booking.getStatus())) {
            throw new IllegalStateException("Booking is not awaiting confirmation");
        }

        User staff = userRepository.findByUsername(staffUsername).orElseThrow();

        if (approved) {
            booking.setStatus("CONFIRMED");
            booking.setConfirmedAt(LocalDateTime.now());
            booking.setConfirmedBy(staff);
            // Generate final ticket code here if needed, or keep the UUID
        } else {
            booking.setStatus("CANCELLED");
            bookingSeatRepository.deleteByBookingId(bookingId);
        }
        bookingRepository.save(booking);
    }

    @Override
    @Transactional
    public Booking validateTicket(String ticketCode, String staffUsername) {
        Booking booking = findByTicketCode(ticketCode);
        
        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new IllegalStateException("Ticket is not in CONFIRMED state. Current status: " + booking.getStatus());
        }
        
        if (booking.getValidatedAt() != null) {
            throw new IllegalStateException("Ticket has already been used on " + booking.getValidatedAt());
        }

        User staff = userRepository.findByUsername(staffUsername).orElseThrow();
        
        booking.setValidatedAt(LocalDateTime.now());
        booking.setValidatedBy(staff);
        
        return bookingRepository.save(booking);
    }

    @Override
    public List<Booking> getActiveMovieBookings() {
        return bookingRepository.findActiveMovieBookings();
    }
}
