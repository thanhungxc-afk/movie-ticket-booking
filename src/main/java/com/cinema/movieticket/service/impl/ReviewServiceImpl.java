package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.dto.ReviewDTO;
import com.cinema.movieticket.entity.Booking;
import com.cinema.movieticket.entity.Movie;
import com.cinema.movieticket.entity.Review;
import com.cinema.movieticket.entity.User;
import com.cinema.movieticket.repository.BookingRepository;
import com.cinema.movieticket.repository.MovieRepository;
import com.cinema.movieticket.repository.ReviewRepository;
import com.cinema.movieticket.repository.UserRepository;
import com.cinema.movieticket.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final MovieRepository movieRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;

    @Override
    public boolean canReview(Long movieId, String username) {
        User user = userRepository.findByUsername(username).orElseThrow();
        
        // Has already reviewed?
        if (reviewRepository.existsByUserIdAndMovieId(user.getId(), movieId)) {
            return false;
        }

        // Check if there is any CONFIRMED booking for this movie
        Page<Booking> bookings = bookingRepository.findByUserIdAndStatus(user.getId(), "CONFIRMED", PageRequest.of(0, 100));
        return bookings.getContent().stream()
                .anyMatch(b -> b.getShowtime().getMovie().getId().equals(movieId));
    }

    @Override
    @Transactional
    public void addReview(ReviewDTO dto, String username) {
        if (!canReview(dto.getMovieId(), username)) {
            throw new IllegalStateException("You are not eligible to review this movie or have already reviewed it.");
        }

        User user = userRepository.findByUsername(username).orElseThrow();
        Movie movie = movieRepository.findById(dto.getMovieId()).orElseThrow();

        Review review = new Review();
        review.setUser(user);
        review.setMovie(movie);
        review.setRating(dto.getRating());
        review.setComment(dto.getComment());
        reviewRepository.save(review);

        // Update Movie Avg Rating
        int totalReviews = movie.getReviewCount();
        BigDecimal currentAvg = movie.getAvgRating();
        
        BigDecimal newTotalScore = currentAvg.multiply(new BigDecimal(totalReviews)).add(new BigDecimal(dto.getRating()));
        int newReviewCount = totalReviews + 1;
        BigDecimal newAvg = newTotalScore.divide(new BigDecimal(newReviewCount), 1, RoundingMode.HALF_UP);

        movie.setReviewCount(newReviewCount);
        movie.setAvgRating(newAvg);
        movieRepository.save(movie);
    }
}
