package com.cinema.movieticket.controller.customer;

import com.cinema.movieticket.dto.ReviewDTO;
import com.cinema.movieticket.entity.Booking;
import com.cinema.movieticket.service.BookingService;
import com.cinema.movieticket.service.MovieService;
import com.cinema.movieticket.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import com.cinema.movieticket.entity.User;
import com.cinema.movieticket.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final BookingService bookingService;
    private final ReviewService reviewService;
    private final MovieService movieService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/history")
    public String ticketHistory(@RequestParam(defaultValue = "0") int page,
                                @RequestParam(required = false) String status,
                                Principal principal,
                                Model model) {
        Page<Booking> bookingPage = bookingService.getBookingsByUser(
                principal.getName(), status, PageRequest.of(page, 10, Sort.by("createdAt").descending()));
        
        model.addAttribute("bookings", bookingPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", bookingPage.getTotalPages());
        model.addAttribute("status", status);
        model.addAttribute("pageTitle", "Ticket History");
        return "customer/history";
    }

    @GetMapping("/payment")
    public String showPaymentPage(@RequestParam(required = false) String code,
                                  Principal principal,
                                  Model model) {
        model.addAttribute("pageTitle", "Payment Confirmation");
        
        if (code != null && !code.trim().isEmpty()) {
            try {
                Booking booking = bookingService.findByTicketCode(code.trim());
                if (!booking.getUser().getUsername().equals(principal.getName())) {
                    model.addAttribute("errorMessage", "You do not have permission to view this ticket's payment.");
                } else if (!"PENDING".equals(booking.getStatus())) {
                    model.addAttribute("errorMessage", "This booking is not pending payment (Current status: " + booking.getStatus() + ").");
                } else {
                    model.addAttribute("booking", booking);
                    model.addAttribute("seats", booking.getBookingSeats());
                    model.addAttribute("foods", booking.getBookingFoods());
                }
            } catch (Exception e) {
                model.addAttribute("errorMessage", "Ticket not found with code: " + code);
            }
        }
        
        Page<Booking> pendingPage = bookingService.getBookingsByUser(
                principal.getName(), "PENDING", PageRequest.of(0, 100, Sort.by("createdAt").descending()));
        model.addAttribute("pendingBookings", pendingPage.getContent());
        model.addAttribute("code", code);
        
        return "customer/payment";
    }

    @PostMapping("/payment")
    public String submitPayment(@RequestParam Long bookingId,
                                @RequestParam String paymentNote,
                                Principal principal,
                                RedirectAttributes redirectAttributes) {
        try {
            bookingService.submitPayment(bookingId, paymentNote, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Payment confirmation submitted. Please wait for staff to confirm.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/customer/history";
    }

    @PostMapping("/cancel")
    public String cancelTicket(@RequestParam Long bookingId,
                               Principal principal,
                               RedirectAttributes redirectAttributes) {
        try {
            bookingService.cancelBooking(bookingId, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Booking cancelled successfully.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/customer/history";
    }

    @GetMapping("/review/{movieId}")
    public String showReviewForm(@PathVariable Long movieId, Principal principal, Model model, RedirectAttributes redirectAttributes) {
        if (!reviewService.canReview(movieId, principal.getName())) {
            redirectAttributes.addFlashAttribute("errorMessage", "You must have a confirmed booking to review this movie, or you have already reviewed it.");
            return "redirect:/movies/" + movieId;
        }

        ReviewDTO dto = new ReviewDTO();
        dto.setMovieId(movieId);
        model.addAttribute("reviewDTO", dto);
        model.addAttribute("movie", movieService.findById(movieId));
        return "customer/review-form";
    }

    @PostMapping("/review")
    public String submitReview(@Valid @ModelAttribute("reviewDTO") ReviewDTO reviewDTO,
                               BindingResult result,
                               Principal principal,
                               Model model) {
        if (result.hasErrors()) {
            model.addAttribute("movie", movieService.findById(reviewDTO.getMovieId()));
            return "customer/review-form";
        }

        try {
            reviewService.addReview(reviewDTO, principal.getName());
            return "redirect:/movies/" + reviewDTO.getMovieId() + "?reviewSuccess=true";
        } catch (IllegalStateException e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("movie", movieService.findById(reviewDTO.getMovieId()));
            return "customer/review-form";
        }
    }

    @GetMapping("/profile")
    public String showProfile(Principal principal, Model model) {
        User user = userRepository.findByUsername(principal.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        model.addAttribute("user", user);
        model.addAttribute("pageTitle", "Edit Profile");
        return "customer/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(Principal principal,
                                @RequestParam String fullName,
                                @RequestParam String email,
                                @RequestParam String phone,
                                @RequestParam(required = false) String password,
                                RedirectAttributes redirectAttributes) {
        try {
            User user = userRepository.findByUsername(principal.getName())
                    .orElseThrow(() -> new IllegalArgumentException("User not found"));

            if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmail(email)) {
                throw new IllegalArgumentException("Email already in use!");
            }

            user.setFullName(fullName);
            user.setEmail(email);
            user.setPhone(phone);

            if (password != null && !password.trim().isEmpty()) {
                user.setPassword(passwordEncoder.encode(password));
            }

            userRepository.save(user);
            redirectAttributes.addFlashAttribute("successMessage", "Profile updated successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/customer/profile";
    }
}
