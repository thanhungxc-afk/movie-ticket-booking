package com.cinema.movieticket.controller.customer;

import com.cinema.movieticket.entity.Movie;
import com.cinema.movieticket.entity.Review;
import com.cinema.movieticket.entity.Showtime;
import com.cinema.movieticket.repository.ReviewRepository;
import com.cinema.movieticket.service.MovieService;
import com.cinema.movieticket.service.ShowtimeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class PublicController {

    private final MovieService movieService;
    private final ShowtimeService showtimeService;
    private final ReviewRepository reviewRepository; // For fetching reviews directly here

    @GetMapping("/")
    public String home(Model model) {
        Page<Movie> nowShowing = movieService.findMovies(null, "NOW_SHOWING", PageRequest.of(0, 8, Sort.by("releaseDate").descending()));
        Page<Movie> comingSoon = movieService.findMovies(null, "COMING_SOON", PageRequest.of(0, 4, Sort.by("releaseDate").ascending()));
        
        model.addAttribute("pageTitle", "Home");
        model.addAttribute("nowShowing", nowShowing.getContent());
        model.addAttribute("comingSoon", comingSoon.getContent());
        return "customer/home";
    }

    @GetMapping("/movies")
    public String browseMovies(@RequestParam(defaultValue = "0") int page,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(required = false) String status,
                               Model model) {
        Page<Movie> moviePage = movieService.findMovies(keyword, status, PageRequest.of(page, 12, Sort.by("releaseDate").descending()));
        
        model.addAttribute("pageTitle", "Movies");
        model.addAttribute("movies", moviePage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", moviePage.getTotalPages());
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        return "customer/movie-list";
    }

    @GetMapping("/movies/{id}")
    public String movieDetail(@PathVariable Long id, 
                              @RequestParam(defaultValue = "0") int reviewPage,
                              Model model) {
        Movie movie = movieService.findById(id);
        Page<Review> reviews = reviewRepository.findByMovieId(id, PageRequest.of(reviewPage, 10, Sort.by("createdAt").descending()));
        
        model.addAttribute("pageTitle", movie.getTitle());
        model.addAttribute("movie", movie);
        model.addAttribute("reviews", reviews.getContent());
        model.addAttribute("reviewCurrentPage", reviewPage);
        model.addAttribute("reviewTotalPages", reviews.getTotalPages());
        return "customer/movie-detail";
    }

    @GetMapping("/showtimes")
    public String viewShowtimes(@RequestParam(defaultValue = "0") int page, Model model) {
        // In a real app, we would filter by Date > Now and Status = OPEN
        // For simplicity, we just fetch all OPEN showtimes
        Page<Showtime> showtimes = showtimeService.findAll(PageRequest.of(page, 20, Sort.by("startTime").ascending()));
        
        model.addAttribute("pageTitle", "Showtimes");
        model.addAttribute("showtimes", showtimes.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", showtimes.getTotalPages());
        return "customer/showtime-list";
    }
}
