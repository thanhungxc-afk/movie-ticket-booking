package com.cinema.movieticket.service;

import com.cinema.movieticket.dto.ReviewDTO;

public interface ReviewService {
    void addReview(ReviewDTO dto, String username);
    boolean canReview(Long movieId, String username);
}
