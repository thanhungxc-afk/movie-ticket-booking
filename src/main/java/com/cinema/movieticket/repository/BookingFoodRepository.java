package com.cinema.movieticket.repository;

import com.cinema.movieticket.entity.BookingFood;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingFoodRepository extends JpaRepository<BookingFood, Long> {
    List<BookingFood> findByBookingId(Long bookingId);
    void deleteByBookingId(Long bookingId);
}
