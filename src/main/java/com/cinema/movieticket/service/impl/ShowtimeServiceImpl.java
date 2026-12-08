package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.dto.ShowtimeDTO;
import com.cinema.movieticket.entity.Movie;
import com.cinema.movieticket.entity.Showtime;
import com.cinema.movieticket.entity.Theater;
import com.cinema.movieticket.repository.MovieRepository;
import com.cinema.movieticket.repository.ShowtimeRepository;
import com.cinema.movieticket.repository.TheaterRepository;
import com.cinema.movieticket.service.ShowtimeService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ShowtimeServiceImpl implements ShowtimeService {

    private final ShowtimeRepository showtimeRepository;
    private final MovieRepository movieRepository;
    private final TheaterRepository theaterRepository;

    @Override
    public Page<Showtime> findAll(Pageable pageable) {
        return showtimeRepository.findAll(pageable);
    }

    @Override
    public Showtime findById(Long id) {
        return showtimeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid showtime Id:" + id));
    }

    @Override
    @Transactional
    public void saveShowtime(ShowtimeDTO dto) {
        if (dto.getStartTime().isAfter(dto.getEndTime())) {
            throw new IllegalArgumentException("Start time must be before end time");
        }

        if (hasTimeConflict(dto.getTheaterId(), dto.getStartTime(), dto.getEndTime(), dto.getId())) {
            throw new IllegalArgumentException("Showtime conflicts with an existing showtime in this theater");
        }

        Movie movie = movieRepository.findById(dto.getMovieId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid movie Id"));
        Theater theater = theaterRepository.findById(dto.getTheaterId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid theater Id"));

        Showtime showtime = new Showtime();
        if (dto.getId() != null) {
            showtime = findById(dto.getId());
        }

        showtime.setMovie(movie);
        showtime.setTheater(theater);
        showtime.setStartTime(dto.getStartTime());
        showtime.setEndTime(dto.getEndTime());
        showtime.setPrice(dto.getPrice());
        showtime.setStatus(dto.getStatus());

        showtimeRepository.save(showtime);
    }

    @Override
    @Transactional
    public void deleteShowtime(Long id) {
        showtimeRepository.deleteById(id);
    }

    @Override
    public boolean hasTimeConflict(Long theaterId, LocalDateTime start, LocalDateTime end, Long excludeShowtimeId) {
        Specification<Showtime> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("theater").get("id"), theaterId));
            
            // Conflict logic: (start < existingEnd) AND (end > existingStart)
            predicates.add(cb.lessThan(cb.literal(start), root.get("endTime")));
            predicates.add(cb.greaterThan(cb.literal(end), root.get("startTime")));

            if (excludeShowtimeId != null) {
                predicates.add(cb.notEqual(root.get("id"), excludeShowtimeId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        
        return showtimeRepository.count(spec) > 0;
    }
}
