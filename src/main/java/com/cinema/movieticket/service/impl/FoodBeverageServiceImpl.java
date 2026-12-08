package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.entity.*;
import com.cinema.movieticket.repository.*;
import com.cinema.movieticket.service.FoodBeverageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class FoodBeverageServiceImpl implements FoodBeverageService {

    private final FoodBeverageRepository foodBeverageRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final MovieRepository movieRepository;
    private final TheaterRepository theaterRepository;
    private final ShowtimeRepository showtimeRepository;

    @Override
    public List<FoodBeverage> getAllActive() {
        return foodBeverageRepository.findByStatus("ACTIVE");
    }

    @Override
    public FoodBeverage getById(Long id) {
        return foodBeverageRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Food/Beverage not found with ID: " + id));
    }

    @Override
    public List<BookingFood> getFoodByBooking(Long bookingId) {
        return bookingFoodRepository.findByBookingId(bookingId);
    }

    @Override
    @Transactional
    public Booking addFoodToBooking(Long bookingId, Map<Long, Integer> foodQuantities) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found with ID: " + bookingId));

        BigDecimal foodTotal = BigDecimal.ZERO;
        List<BookingFood> bookingFoods = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : foodQuantities.entrySet()) {
            Long foodId = entry.getKey();
            Integer qty = entry.getValue();
            if (qty == null || qty <= 0) continue;

            FoodBeverage fb = getById(foodId);
            BookingFood bf = BookingFood.builder()
                    .booking(booking)
                    .foodBeverage(fb)
                    .quantity(qty)
                    .price(fb.getPrice())
                    .build();

            bookingFoods.add(bf);
            foodTotal = foodTotal.add(fb.getPrice().multiply(BigDecimal.valueOf(qty)));
        }

        if (!bookingFoods.isEmpty()) {
            bookingFoodRepository.saveAll(bookingFoods);
            booking.setTotalPrice(booking.getTotalPrice().add(foodTotal));
            return bookingRepository.save(booking);
        }

        return booking;
    }

    @Override
    @Transactional
    public Booking createStandaloneOrder(Map<Long, Integer> foodQuantities, String staffUsername) {
        User staff = userRepository.findByUsername(staffUsername)
                .orElseThrow(() -> new IllegalArgumentException("Staff user not found"));

        // Get or create dummy F&B Movie
        Movie fbMovie = movieRepository.findAll().stream()
                .filter(m -> "Food & Beverage Standalone".equals(m.getTitle()))
                .findFirst()
                .orElseGet(() -> movieRepository.save(Movie.builder()
                        .title("Food & Beverage Standalone")
                        .description("Standalone Food & Beverage Sales")
                        .durationMinutes(0)
                        .genre("F&B")
                        .status("NOW_SHOWING")
                        .avgRating(BigDecimal.ZERO)
                        .reviewCount(0)
                        .build()));

        // Get or create dummy F&B Theater
        Theater fbTheater = theaterRepository.findAll().stream()
                .filter(t -> "Counter".equals(t.getName()))
                .findFirst()
                .orElseGet(() -> theaterRepository.save(Theater.builder()
                        .name("Counter")
                        .location("Lobby")
                        .totalSeats(0)
                        .build()));

        // Get or create dummy F&B Showtime
        Showtime fbShowtime = showtimeRepository.findAll().stream()
                .filter(s -> s.getMovie().getId().equals(fbMovie.getId()) && s.getTheater().getId().equals(fbTheater.getId()))
                .findFirst()
                .orElseGet(() -> showtimeRepository.save(Showtime.builder()
                        .movie(fbMovie)
                        .theater(fbTheater)
                        .startTime(LocalDateTime.now())
                        .price(BigDecimal.ZERO)
                        .status("OPEN")
                        .build()));

        Booking booking = Booking.builder()
                .user(staff)
                .showtime(fbShowtime)
                .bookingTime(LocalDateTime.now())
                .status("CONFIRMED")
                .paidAt(LocalDateTime.now())
                .confirmedAt(LocalDateTime.now())
                .confirmedBy(staff)
                .ticketCode("FB-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase())
                .totalPrice(BigDecimal.ZERO)
                .paymentNote("Staff Standalone Sale")
                .build();

        booking = bookingRepository.save(booking);

        BigDecimal foodTotal = BigDecimal.ZERO;
        List<BookingFood> bookingFoods = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : foodQuantities.entrySet()) {
            Long foodId = entry.getKey();
            Integer qty = entry.getValue();
            if (qty == null || qty <= 0) continue;

            FoodBeverage fb = getById(foodId);
            BookingFood bf = BookingFood.builder()
                    .booking(booking)
                    .foodBeverage(fb)
                    .quantity(qty)
                    .price(fb.getPrice())
                    .build();

            bookingFoods.add(bf);
            foodTotal = foodTotal.add(fb.getPrice().multiply(BigDecimal.valueOf(qty)));
        }

        booking.setTotalPrice(foodTotal);
        bookingFoodRepository.saveAll(bookingFoods);
        return bookingRepository.save(booking);
    }
}
