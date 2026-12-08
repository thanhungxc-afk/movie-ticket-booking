package com.cinema.movieticket.service;

import com.cinema.movieticket.dto.MovieDTO;
import com.cinema.movieticket.entity.Movie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MovieService {
    Page<Movie> findMovies(String keyword, String status, Pageable pageable);
    Movie findById(Long id);
    void saveMovie(MovieDTO movieDTO);
    void deleteMovie(Long id);
}
