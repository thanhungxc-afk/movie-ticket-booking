package com.cinema.movieticket.controller.admin;

import com.cinema.movieticket.dto.ShowtimeDTO;
import com.cinema.movieticket.entity.Showtime;
import com.cinema.movieticket.service.MovieService;
import com.cinema.movieticket.service.ShowtimeService;
import com.cinema.movieticket.service.TheaterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/admin/showtimes")
@RequiredArgsConstructor
public class ShowtimeAdminController {

    private final ShowtimeService showtimeService;
    private final MovieService movieService;
    private final TheaterService theaterService;

    @GetMapping
    public String listShowtimes(@RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "10") int size,
                                @RequestParam(defaultValue = "startTime") String sortBy,
                                @RequestParam(defaultValue = "desc") String sortDir,
                                Model model) {
        Sort sort = sortDir.equalsIgnoreCase(Sort.Direction.ASC.name()) ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Page<Showtime> showtimePage = showtimeService.findAll(PageRequest.of(page, size, sort));
        
        model.addAttribute("showtimes", showtimePage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", showtimePage.getTotalPages());
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("sortDir", sortDir);
        return "admin/showtime/list";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("showtimeDTO", new ShowtimeDTO());
        model.addAttribute("movies", movieService.findMovies(null, null, PageRequest.of(0, 100)).getContent());
        model.addAttribute("theaters", theaterService.findAll());
        return "admin/showtime/form";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Showtime showtime = showtimeService.findById(id);
        ShowtimeDTO dto = new ShowtimeDTO();
        dto.setId(showtime.getId());
        dto.setMovieId(showtime.getMovie().getId());
        dto.setTheaterId(showtime.getTheater().getId());
        dto.setStartTime(showtime.getStartTime());
        dto.setEndTime(showtime.getEndTime());
        dto.setPrice(showtime.getPrice());
        dto.setStatus(showtime.getStatus());
        
        model.addAttribute("showtimeDTO", dto);
        model.addAttribute("movies", movieService.findMovies(null, null, PageRequest.of(0, 100)).getContent());
        model.addAttribute("theaters", theaterService.findAll());
        return "admin/showtime/form";
    }

    @PostMapping("/save")
    public String saveShowtime(@Valid @ModelAttribute("showtimeDTO") ShowtimeDTO showtimeDTO,
                               BindingResult result,
                               Model model) {
        if (result.hasErrors()) {
            model.addAttribute("movies", movieService.findMovies(null, null, PageRequest.of(0, 100)).getContent());
            model.addAttribute("theaters", theaterService.findAll());
            return "admin/showtime/form";
        }
        
        try {
            showtimeService.saveShowtime(showtimeDTO);
            return "redirect:/admin/showtimes?success";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("movies", movieService.findMovies(null, null, PageRequest.of(0, 100)).getContent());
            model.addAttribute("theaters", theaterService.findAll());
            return "admin/showtime/form";
        }
    }

    @GetMapping("/delete/{id}")
    public String deleteShowtime(@PathVariable Long id) {
        showtimeService.deleteShowtime(id);
        return "redirect:/admin/showtimes?deleted";
    }
}
