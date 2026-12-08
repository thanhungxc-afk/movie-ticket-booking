package com.cinema.movieticket.repository;

import com.cinema.movieticket.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByTheaterId(Long theaterId);
    List<Seat> findByTheaterIdAndSeatRow(Long theaterId, String seatRow);
    void deleteByTheaterId(Long theaterId);
    void deleteByTheaterIdAndSeatRow(Long theaterId, String seatRow);
}
