package com.cinema.movieticket.service;

import com.cinema.movieticket.dto.BookingRequestDTO;
import com.cinema.movieticket.entity.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface BookingService {
    Booking createBooking(BookingRequestDTO requestDTO, String username);
    Booking updateBookingSeats(Long bookingId, List<Long> seatIds);
    void saveFoodSelection(Long bookingId, List<Long> foodIds, List<Integer> quantities);
    Booking findById(Long id);
    Booking findByTicketCode(String ticketCode);
    void submitPayment(Long bookingId, String paymentNote, String username);
    Page<Booking> getBookingsByUser(String username, String status, Pageable pageable);
    void cancelBooking(Long bookingId, String username);
    
    // For Staff/Admin
    Page<Booking> findAll(Pageable pageable);
    Page<Booking> findByStatus(String status, Pageable pageable);
    void approvePayment(Long bookingId, boolean approved, String staffUsername);
    Booking validateTicket(String ticketCode, String staffUsername);
    List<Booking> getActiveMovieBookings();
}
