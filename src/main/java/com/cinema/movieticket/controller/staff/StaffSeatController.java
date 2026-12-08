package com.cinema.movieticket.controller.staff;

import com.cinema.movieticket.entity.Seat;
import com.cinema.movieticket.entity.Theater;
import com.cinema.movieticket.entity.Showtime;
import com.cinema.movieticket.repository.SeatRepository;
import com.cinema.movieticket.repository.ShowtimeRepository;
import com.cinema.movieticket.repository.BookingSeatRepository;
import com.cinema.movieticket.service.TheaterService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/staff/theaters")
@RequiredArgsConstructor
public class StaffSeatController {

    private final TheaterService theaterService;
    private final SeatRepository seatRepository;
    private final ShowtimeRepository showtimeRepository;
    private final BookingSeatRepository bookingSeatRepository;

    @GetMapping
    public String listTheaters(Model model) {
        List<Theater> theaters = theaterService.findAll();
        model.addAttribute("theaters", theaters);
        return "staff/theaters";
    }

    @GetMapping("/{id}/seats")
    public String manageSeats(@PathVariable Long id,
                             @RequestParam(required = false) Long showtimeId,
                             Model model) {
        Theater theater = theaterService.findById(id);
        List<Seat> seats = theaterService.getSeatsByTheaterId(id);
        List<Showtime> showtimes = showtimeRepository.findByTheaterId(id);
        
        List<Long> bookedSeatIds = new ArrayList<>();
        if (showtimeId != null) {
            bookedSeatIds = bookingSeatRepository.findBookedSeatIdsByShowtime(showtimeId);
        }
        
        model.addAttribute("theater", theater);
        model.addAttribute("seats", seats);
        model.addAttribute("showtimes", showtimes);
        model.addAttribute("selectedShowtimeId", showtimeId);
        model.addAttribute("bookedSeatIds", bookedSeatIds);
        return "staff/seats";
    }

    @PostMapping("/{theaterId}/seats/update")
    public String updateSeat(@PathVariable Long theaterId,
                             @RequestParam Long seatId,
                             @RequestParam String type,
                             @RequestParam String status,
                             @RequestParam(required = false) Long showtimeId,
                             RedirectAttributes redirectAttributes) {
        try {
            Seat seat = seatRepository.findById(seatId)
                    .orElseThrow(() -> new IllegalArgumentException("Seat not found"));
            seat.setType(type);
            seat.setStatus(status);
            seatRepository.save(seat);
            redirectAttributes.addFlashAttribute("successMessage", "Seat " + seat.getSeatRow() + seat.getSeatNumber() + " updated successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/theaters/" + theaterId + "/seats" + (showtimeId != null ? "?showtimeId=" + showtimeId : "");
    }
}
