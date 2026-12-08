package com.cinema.movieticket.controller.customer;

import com.cinema.movieticket.dto.BookingRequestDTO;
import com.cinema.movieticket.entity.Booking;
import com.cinema.movieticket.entity.BookingSeat;
import com.cinema.movieticket.entity.BookingFood;
import com.cinema.movieticket.entity.FoodBeverage;
import com.cinema.movieticket.entity.Seat;
import com.cinema.movieticket.entity.Showtime;
import com.cinema.movieticket.repository.BookingSeatRepository;
import com.cinema.movieticket.repository.BookingFoodRepository;
import com.cinema.movieticket.repository.FoodBeverageRepository;
import com.cinema.movieticket.service.BookingService;
import com.cinema.movieticket.service.ShowtimeService;
import com.cinema.movieticket.service.TheaterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/booking")
@RequiredArgsConstructor
public class BookingController {

    private final ShowtimeService showtimeService;
    private final TheaterService theaterService;
    private final BookingService bookingService;
    private final BookingSeatRepository bookingSeatRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final FoodBeverageRepository foodBeverageRepository;

    @GetMapping("/seats")
    public String showSeatMap(@RequestParam Long showtimeId, Model model) {
        Showtime showtime = showtimeService.findById(showtimeId);
        List<Seat> allSeats = theaterService.getSeatsByTheaterId(showtime.getTheater().getId());
        
        // Find which seats are already booked for this showtime (excluding cancelled ones)
        List<Long> bookedSeatIds = bookingSeatRepository.findBookedSeatIdsByShowtime(showtimeId);

        model.addAttribute("showtime", showtime);
        model.addAttribute("seats", allSeats);
        model.addAttribute("bookedSeatIds", bookedSeatIds);
        model.addAttribute("pageTitle", "Select Seats");
        
        BookingRequestDTO requestDTO = new BookingRequestDTO();
        requestDTO.setShowtimeId(showtimeId);
        model.addAttribute("bookingRequest", requestDTO);
        
        return "customer/seat-map";
    }

    @PostMapping("/create")
    public String createBooking(@Valid @ModelAttribute("bookingRequest") BookingRequestDTO requestDTO,
                                BindingResult result,
                                Principal principal,
                                RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please select at least one seat.");
            return "redirect:/booking/seats?showtimeId=" + requestDTO.getShowtimeId();
        }

        try {
            Booking booking = bookingService.createBooking(requestDTO, principal.getName());
            return "redirect:/booking/food/" + booking.getId();
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/booking/seats?showtimeId=" + requestDTO.getShowtimeId();
        }
    }

    @GetMapping("/food/{id}")
    public String showFoodSelection(@PathVariable Long id, Principal principal, Model model) {
        Booking booking = bookingService.findById(id);
        
        if (!booking.getUser().getUsername().equals(principal.getName())) {
            return "redirect:/403";
        }
        if (!"PENDING".equals(booking.getStatus())) {
            return "redirect:/booking/summary/" + id;
        }
        
        List<FoodBeverage> activeFoods = foodBeverageRepository.findByStatus("ACTIVE");
        List<BookingFood> selectedFoods = bookingFoodRepository.findByBookingId(id);
        List<BookingSeat> seats = bookingSeatRepository.findByBookingId(id);
        
        java.util.Map<Long, Integer> foodQtyMap = selectedFoods.stream()
                .collect(Collectors.toMap(bf -> bf.getFoodBeverage().getId(), BookingFood::getQuantity));
        
        model.addAttribute("booking", booking);
        model.addAttribute("foods", activeFoods);
        model.addAttribute("foodQtyMap", foodQtyMap);
        model.addAttribute("seats", seats);
        model.addAttribute("pageTitle", "Select Food & Beverages");
        return "customer/food-selection";
    }

    @PostMapping("/food/save")
    public String saveFoodSelection(@RequestParam Long bookingId,
                                    @RequestParam(value = "foodIds", required = false) List<Long> foodIds,
                                    @RequestParam(value = "quantities", required = false) List<Integer> quantities,
                                    Principal principal,
                                    RedirectAttributes redirectAttributes) {
        Booking booking = bookingService.findById(bookingId);
        if (!booking.getUser().getUsername().equals(principal.getName())) {
            return "redirect:/403";
        }
        if (!"PENDING".equals(booking.getStatus())) {
            return "redirect:/booking/summary/" + bookingId;
        }
        
        try {
            bookingService.saveFoodSelection(bookingId, foodIds, quantities);
            return "redirect:/booking/summary/" + bookingId;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/booking/food/" + bookingId;
        }
    }

    @GetMapping("/edit/{bookingId}")
    public String editBooking(@PathVariable Long bookingId, Principal principal, Model model) {
        Booking booking = bookingService.findById(bookingId);
        
        if (!booking.getUser().getUsername().equals(principal.getName())) {
            return "redirect:/403";
        }
        if (!"PENDING".equals(booking.getStatus())) {
            return "redirect:/booking/summary/" + bookingId;
        }
        
        Showtime showtime = booking.getShowtime();
        List<Seat> allSeats = theaterService.getSeatsByTheaterId(showtime.getTheater().getId());
        
        // Find seats booked by others for this showtime (excluding current booking seats)
        List<BookingSeat> otherBookedSeats = bookingSeatRepository.findByShowtimeId(showtime.getId()).stream()
                .filter(bs -> !bs.getBooking().getId().equals(bookingId) && !"CANCELLED".equals(bs.getBooking().getStatus()))
                .collect(Collectors.toList());
        
        List<Long> bookedSeatIds = otherBookedSeats.stream()
                .map(bs -> bs.getSeat().getId())
                .collect(Collectors.toList());
               
        // Current seats selected by this booking
        List<Long> currentSeatIds = bookingSeatRepository.findByBookingId(bookingId).stream()
                .map(bs -> bs.getSeat().getId())
                .collect(Collectors.toList());
               
        model.addAttribute("booking", booking);
        model.addAttribute("showtime", showtime);
        model.addAttribute("seats", allSeats);
        model.addAttribute("bookedSeatIds", bookedSeatIds);
        model.addAttribute("currentSeatIds", currentSeatIds);
        model.addAttribute("bookingId", bookingId);
        model.addAttribute("pageTitle", "Edit Booking");
        
        BookingRequestDTO requestDTO = new BookingRequestDTO();
        requestDTO.setShowtimeId(showtime.getId());
        requestDTO.setSeatIds(currentSeatIds);
        model.addAttribute("bookingRequest", requestDTO);
        
        return "customer/seat-map";
    }

    @PostMapping("/edit/{bookingId}")
    public String updateBooking(@PathVariable Long bookingId,
                                @Valid @ModelAttribute("bookingRequest") BookingRequestDTO requestDTO,
                                BindingResult result,
                                Principal principal,
                                RedirectAttributes redirectAttributes) {
        Booking booking = bookingService.findById(bookingId);
        if (!booking.getUser().getUsername().equals(principal.getName())) {
            return "redirect:/403";
        }
        
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please select at least one seat.");
            return "redirect:/booking/edit/" + bookingId;
        }
        
        try {
            bookingService.updateBookingSeats(bookingId, requestDTO.getSeatIds());
            return "redirect:/booking/food/" + bookingId;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/booking/edit/" + bookingId;
        }
    }

    @GetMapping("/summary/{id}")
    public String showBookingSummary(@PathVariable Long id, Principal principal, Model model) {
        Booking booking = bookingService.findById(id);
        
        // Security check
        if (!booking.getUser().getUsername().equals(principal.getName())) {
            return "redirect:/403";
        }
        
        List<BookingSeat> seats = bookingSeatRepository.findByBookingId(id);
        List<BookingFood> foods = bookingFoodRepository.findByBookingId(id);
        
        model.addAttribute("booking", booking);
        model.addAttribute("seats", seats);
        model.addAttribute("foods", foods);
        model.addAttribute("pageTitle", "Booking Summary");
        return "customer/booking-summary";
    }
}
