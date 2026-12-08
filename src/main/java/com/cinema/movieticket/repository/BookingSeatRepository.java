package com.cinema.movieticket.repository;

import com.cinema.movieticket.entity.BookingSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingSeatRepository extends JpaRepository<BookingSeat, Long> {
    List<BookingSeat> findByShowtimeId(Long showtimeId);
    List<BookingSeat> findByBookingId(Long bookingId);
    void deleteByBookingId(Long bookingId);

    @org.springframework.data.jpa.repository.Query("SELECT bs.seat.id FROM BookingSeat bs WHERE bs.showtime.id = :showtimeId AND bs.booking.status != 'CANCELLED'")
    List<Long> findBookedSeatIdsByShowtime(@org.springframework.data.repository.query.Param("showtimeId") Long showtimeId);
}
