package com.cinema.movieticket.service;

import com.cinema.movieticket.dto.ShowtimeDTO;
import com.cinema.movieticket.entity.Showtime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ShowtimeService {
    Page<Showtime> findAll(Pageable pageable);
    Showtime findById(Long id);
    void saveShowtime(ShowtimeDTO dto);
    void deleteShowtime(Long id);
    boolean hasTimeConflict(Long theaterId, java.time.LocalDateTime start, java.time.LocalDateTime end, Long excludeShowtimeId);
}
