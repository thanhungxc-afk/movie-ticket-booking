package com.cinema.movieticket.service;

import com.cinema.movieticket.dto.AddRowDTO;
import com.cinema.movieticket.dto.SeatGenerationDTO;
import com.cinema.movieticket.dto.TheaterDTO;
import com.cinema.movieticket.entity.Seat;
import com.cinema.movieticket.entity.Theater;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TheaterService {
    Page<Theater> findAll(Pageable pageable);
    List<Theater> findAll();
    Theater findById(Long id);
    void saveTheater(TheaterDTO dto);
    void deleteTheater(Long id);

    List<Seat> getSeatsByTheaterId(Long theaterId);
    void generateSeats(SeatGenerationDTO dto);
    void addRow(AddRowDTO dto);
    void toggleSeatType(Long seatId);
    void deleteRow(Long theaterId, String rowName);
    void deleteSeatsByTheaterId(Long theaterId);
}
