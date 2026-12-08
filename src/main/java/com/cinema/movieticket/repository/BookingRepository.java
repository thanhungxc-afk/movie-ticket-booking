package com.cinema.movieticket.repository;

import com.cinema.movieticket.entity.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {
    Page<Booking> findByUserId(Long userId, Pageable pageable);
    Page<Booking> findByUserIdAndStatus(Long userId, String status, Pageable pageable);
    Optional<Booking> findByTicketCode(String ticketCode);

    @Query("SELECT b.showtime.movie.title as movieTitle, COUNT(b.id) as totalTickets, SUM(b.totalPrice) as totalRevenue " +
           "FROM Booking b WHERE b.status = 'CONFIRMED' AND b.bookingTime >= :startDate AND b.bookingTime <= :endDate " +
           "GROUP BY b.showtime.movie.title ORDER BY totalRevenue DESC")
    List<Object[]> getRevenueByMovie(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);

    @Query("SELECT b FROM Booking b WHERE b.status = :status AND b.showtime.startTime >= :startOfDay AND b.showtime.startTime <= :endOfDay ORDER BY b.showtime.startTime ASC")
    Page<Booking> findByStatusAndShowtimeDate(@Param("status") String status, @Param("startOfDay") LocalDateTime startOfDay, @Param("endOfDay") LocalDateTime endOfDay, Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE " +
           "(LOWER(b.ticketCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "b.user.phone LIKE CONCAT('%', :keyword, '%'))")
    Page<Booking> searchBookings(@Param("keyword") String keyword, Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.status = :status AND " +
           "(LOWER(b.ticketCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "b.user.phone LIKE CONCAT('%', :keyword, '%'))")
    Page<Booking> searchBookingsByStatus(@Param("keyword") String keyword, @Param("status") String status, Pageable pageable);

    long countByStatus(String status);

    Page<Booking> findByStatus(String status, Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.status = 'CONFIRMED' AND b.validatedAt IS NULL ORDER BY b.bookingTime DESC")
    Page<Booking> findConfirmedUnchecked(Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.status = 'CONFIRMED' AND b.validatedAt IS NOT NULL ORDER BY b.bookingTime DESC")
    Page<Booking> findCheckedIn(Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.status = 'CONFIRMED' AND b.validatedAt IS NULL AND " +
           "(LOWER(b.ticketCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "b.user.phone LIKE CONCAT('%', :keyword, '%')) ORDER BY b.bookingTime DESC")
    Page<Booking> searchConfirmedUnchecked(@Param("keyword") String keyword, Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.status = 'CONFIRMED' AND b.validatedAt IS NOT NULL AND " +
           "(LOWER(b.ticketCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(b.user.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "b.user.phone LIKE CONCAT('%', :keyword, '%')) ORDER BY b.bookingTime DESC")
    Page<Booking> searchCheckedIn(@Param("keyword") String keyword, Pageable pageable);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.validatedAt >= :startOfDay")
    long countValidatedToday(@Param("startOfDay") LocalDateTime startOfDay);

    @Query("SELECT SUM(b.totalPrice) FROM Booking b WHERE b.status = 'CONFIRMED' AND b.confirmedAt >= :startOfDay")
    java.math.BigDecimal sumRevenueToday(@Param("startOfDay") LocalDateTime startOfDay);

    @Query("SELECT b FROM Booking b JOIN FETCH b.user JOIN FETCH b.showtime s JOIN FETCH s.movie JOIN FETCH s.theater WHERE b.status != 'CANCELLED' AND b.validatedAt IS NULL AND s.movie.title != 'Food & Beverage Standalone' ORDER BY b.bookingTime DESC")
    List<Booking> findActiveMovieBookings();
}
