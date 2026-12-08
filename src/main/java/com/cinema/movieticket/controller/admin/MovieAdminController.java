package com.cinema.movieticket.controller.admin;

import com.cinema.movieticket.dto.MovieDTO;
import com.cinema.movieticket.entity.Movie;
import com.cinema.movieticket.service.MovieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/admin/movies")
@RequiredArgsConstructor
public class MovieAdminController {

    private final MovieService movieService;

    @GetMapping
    public String listMovies(@RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "10") int size,
                             @RequestParam(defaultValue = "id") String sortBy,
                             @RequestParam(defaultValue = "desc") String sortDir,
                             @RequestParam(required = false) String keyword,
                             @RequestParam(required = false) String status,
                             Model model) {
        
        Sort sort = sortDir.equalsIgnoreCase(Sort.Direction.ASC.name()) ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        PageRequest pageable = PageRequest.of(page, size, sort);
        
        Page<Movie> moviePage = movieService.findMovies(keyword, status, pageable);
        
        model.addAttribute("movies", moviePage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", moviePage.getTotalPages());
        model.addAttribute("totalItems", moviePage.getTotalElements());
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("sortDir", sortDir);
        
        return "admin/movie/list";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("movieDTO", new MovieDTO());
        return "admin/movie/form";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Movie movie = movieService.findById(id);
        MovieDTO dto = new MovieDTO();
        dto.setId(movie.getId());
        dto.setTitle(movie.getTitle());
        dto.setDescription(movie.getDescription());
        dto.setDurationMinutes(movie.getDurationMinutes());
        dto.setGenre(movie.getGenre());
        dto.setReleaseDate(movie.getReleaseDate());
        dto.setStatus(movie.getStatus());
        dto.setTrailerUrl(movie.getTrailerUrl());
        dto.setExistingPosterUrl(movie.getPosterUrl());
        
        model.addAttribute("movieDTO", dto);
        return "admin/movie/form";
    }

    @PostMapping("/save")
    public String saveMovie(@Valid @ModelAttribute("movieDTO") MovieDTO movieDTO,
                            BindingResult result,
                            Model model) {
        if (result.hasErrors()) {
            return "admin/movie/form";
        }
        
        // Custom validation for file type could go here
        MultipartFile file = movieDTO.getPosterFile();
        if (file != null && !file.isEmpty()) {
            String contentType = file.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                result.rejectValue("posterFile", "error.posterFile", "Only image files are allowed.");
                return "admin/movie/form";
            }
        }

        movieService.saveMovie(movieDTO);
        return "redirect:/admin/movies?success";
    }

    @GetMapping("/delete/{id}")
    public String deleteMovie(@PathVariable Long id) {
        movieService.deleteMovie(id);
        return "redirect:/admin/movies?deleted";
    }
}
