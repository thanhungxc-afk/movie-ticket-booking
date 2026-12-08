package com.cinema.movieticket.controller.admin;

import com.cinema.movieticket.dto.AddRowDTO;
import com.cinema.movieticket.dto.SeatGenerationDTO;
import com.cinema.movieticket.dto.TheaterDTO;
import com.cinema.movieticket.entity.Seat;
import com.cinema.movieticket.entity.Theater;
import com.cinema.movieticket.service.TheaterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/admin/theaters")
@RequiredArgsConstructor
public class TheaterAdminController {

    private final TheaterService theaterService;

    @GetMapping
    public String listTheaters(@RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "10") int size,
                               Model model) {
        Page<Theater> theaterPage = theaterService.findAll(PageRequest.of(page, size));
        
        model.addAttribute("theaters", theaterPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", theaterPage.getTotalPages());
        return "admin/theater/list";
    }

    @GetMapping("/create")
    public String showCreateForm(Model model) {
        model.addAttribute("theaterDTO", new TheaterDTO());
        return "admin/theater/form";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model) {
        Theater theater = theaterService.findById(id);
        TheaterDTO dto = new TheaterDTO();
        dto.setId(theater.getId());
        dto.setName(theater.getName());
        dto.setLocation(theater.getLocation());
        dto.setTotalSeats(theater.getTotalSeats());
        
        model.addAttribute("theaterDTO", dto);
        return "admin/theater/form";
    }

    @PostMapping("/save")
    public String saveTheater(@Valid @ModelAttribute("theaterDTO") TheaterDTO theaterDTO,
                               BindingResult result,
                               Model model) {
        if (result.hasErrors()) {
            return "admin/theater/form";
        }
        theaterService.saveTheater(theaterDTO);
        return "redirect:/admin/theaters?success";
    }

    @GetMapping("/delete/{id}")
    public String deleteTheater(@PathVariable Long id) {
        theaterService.deleteTheater(id);
        return "redirect:/admin/theaters?deleted";
    }

    // Seat Management

    @GetMapping("/{id}/seats")
    public String manageSeats(@PathVariable Long id, Model model) {
        Theater theater = theaterService.findById(id);
        List<Seat> seats = theaterService.getSeatsByTheaterId(id);
        
        SeatGenerationDTO dto = new SeatGenerationDTO();
        dto.setTheaterId(id);

        AddRowDTO addRowDTO = new AddRowDTO();
        addRowDTO.setTheaterId(id);
        addRowDTO.setRowName(calculateNextRowName(seats));
        
        model.addAttribute("theater", theater);
        model.addAttribute("seats", seats);
        model.addAttribute("seatGenDTO", dto);
        model.addAttribute("addRowDTO", addRowDTO);
        
        return "admin/theater/seats";
    }

    @PostMapping("/{id}/seats/generate")
    public String generateSeats(@PathVariable Long id, 
                                @Valid @ModelAttribute("seatGenDTO") SeatGenerationDTO seatGenDTO,
                                BindingResult result,
                                Model model) {
        if (result.hasErrors()) {
            Theater theater = theaterService.findById(id);
            List<Seat> seats = theaterService.getSeatsByTheaterId(id);
            AddRowDTO addRowDTO = new AddRowDTO();
            addRowDTO.setTheaterId(id);
            addRowDTO.setRowName(calculateNextRowName(seats));
            model.addAttribute("theater", theater);
            model.addAttribute("seats", seats);
            model.addAttribute("addRowDTO", addRowDTO);
            return "admin/theater/seats";
        }
        
        seatGenDTO.setTheaterId(id);
        theaterService.generateSeats(seatGenDTO);
        return "redirect:/admin/theaters/" + id + "/seats?generated";
    }

    @PostMapping("/{id}/seats/add-row")
    public String addRow(@PathVariable Long id,
                         @Valid @ModelAttribute("addRowDTO") AddRowDTO addRowDTO,
                         BindingResult result,
                         Model model) {
        if (result.hasErrors()) {
            Theater theater = theaterService.findById(id);
            List<Seat> seats = theaterService.getSeatsByTheaterId(id);
            SeatGenerationDTO dto = new SeatGenerationDTO();
            dto.setTheaterId(id);
            model.addAttribute("theater", theater);
            model.addAttribute("seats", seats);
            model.addAttribute("seatGenDTO", dto);
            return "admin/theater/seats";
        }
        addRowDTO.setTheaterId(id);
        theaterService.addRow(addRowDTO);
        return "redirect:/admin/theaters/" + id + "/seats?rowAdded";
    }

    @PostMapping("/{id}/seats/toggle/{seatId}")
    public String toggleSeatType(@PathVariable Long id, @PathVariable Long seatId) {
        theaterService.toggleSeatType(seatId);
        return "redirect:/admin/theaters/" + id + "/seats";
    }

    @GetMapping("/{id}/seats/delete-row/{rowName}")
    public String deleteRow(@PathVariable Long id, @PathVariable String rowName) {
        theaterService.deleteRow(id, rowName);
        return "redirect:/admin/theaters/" + id + "/seats?rowDeleted";
    }

    @GetMapping("/{id}/seats/delete")
    public String deleteSeats(@PathVariable Long id) {
        theaterService.deleteSeatsByTheaterId(id);
        return "redirect:/admin/theaters/" + id + "/seats?deleted";
    }

    private String calculateNextRowName(List<Seat> seats) {
        if (seats == null || seats.isEmpty()) {
            return "A";
        }
        String maxRow = seats.stream()
                .map(Seat::getSeatRow)
                .filter(r -> r != null && !r.trim().isEmpty())
                .max(String::compareTo)
                .orElse("A");
        if (maxRow.length() == 1 && maxRow.charAt(0) >= 'A' && maxRow.charAt(0) < 'Z') {
            return String.valueOf((char) (maxRow.charAt(0) + 1));
        }
        return "Row" + (seats.stream().map(Seat::getSeatRow).distinct().count() + 1);
    }
}
