package com.cinema.movieticket.controller.staff;

import com.cinema.movieticket.entity.Booking;
import com.cinema.movieticket.entity.BookingFood;
import com.cinema.movieticket.entity.User;
import com.cinema.movieticket.repository.BookingRepository;
import com.cinema.movieticket.repository.BookingFoodRepository;
import com.cinema.movieticket.repository.BookingSeatRepository;
import com.cinema.movieticket.repository.UserRepository;
import com.cinema.movieticket.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Controller
@RequestMapping("/staff")
@RequiredArgsConstructor
public class StaffController {

    private final BookingService bookingService;
    private final BookingRepository bookingRepository;
    private final BookingFoodRepository bookingFoodRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        
        long pendingPayments = bookingRepository.countByStatus("AWAITING_CONFIRM");
        long checkinsToday = bookingRepository.countValidatedToday(startOfDay);
        java.math.BigDecimal revenueToday = bookingRepository.sumRevenueToday(startOfDay);
        if (revenueToday == null) {
            revenueToday = java.math.BigDecimal.ZERO;
        }

        Page<Booking> recentBookings = bookingRepository.findAll(
                PageRequest.of(0, 5, Sort.by("bookingTime").descending()));

        List<User> customers = userRepository.findAllCustomersList();

        model.addAttribute("pendingPaymentsCount", pendingPayments);
        model.addAttribute("checkinsTodayCount", checkinsToday);
        model.addAttribute("revenueToday", revenueToday);
        model.addAttribute("recentBookings", recentBookings.getContent());
        model.addAttribute("customers", customers);
        
        return "staff/dashboard";
    }

    @GetMapping("/bookings")
    public String manageBookings(@RequestParam(defaultValue = "0") int page,
                                 @RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) String status,
                                 Model model) {
        Page<Booking> bookings;
        PageRequest pageRequest = PageRequest.of(page, 15, Sort.by("bookingTime").descending());

        boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
        String kw = hasKeyword ? keyword.trim() : "";

        if ("CONFIRMED_UNCHECKED".equals(status)) {
            bookings = hasKeyword ? bookingRepository.searchConfirmedUnchecked(kw, pageRequest) : bookingRepository.findConfirmedUnchecked(pageRequest);
        } else if ("CHECKED_IN".equals(status)) {
            bookings = hasKeyword ? bookingRepository.searchCheckedIn(kw, pageRequest) : bookingRepository.findCheckedIn(pageRequest);
        } else if (status != null && !status.isEmpty() && !"ALL".equals(status)) {
            bookings = hasKeyword ? bookingRepository.searchBookingsByStatus(kw, status, pageRequest) : bookingRepository.findByStatus(status, pageRequest);
        } else {
            bookings = hasKeyword ? bookingRepository.searchBookings(kw, pageRequest) : bookingRepository.findAll(pageRequest);
        }

        model.addAttribute("bookings", bookings.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", bookings.getTotalPages());
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status != null ? status : "ALL");
        return "staff/bookings";
    }

    @GetMapping("/bookings/{id}")
    public String viewBookingDetail(@PathVariable Long id, Model model) {
        Booking booking = bookingService.findById(id);
        List<BookingFood> bookingFoods = bookingFoodRepository.findByBookingId(id);
        List<com.cinema.movieticket.entity.BookingSeat> bookingSeats = bookingSeatRepository.findByBookingId(id);
        
        model.addAttribute("booking", booking);
        model.addAttribute("bookingFoods", bookingFoods);
        model.addAttribute("bookingSeats", bookingSeats);
        return "staff/ticket-detail";
    }

    @GetMapping("/tickets/search")
    public String searchTicket(@RequestParam(required = false) String ticketCode,
                               RedirectAttributes redirectAttributes) {
        if (ticketCode == null || ticketCode.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Ticket code cannot be empty.");
            return "redirect:/staff/validate";
        }
        try {
            Booking booking = bookingService.findByTicketCode(ticketCode.trim().toUpperCase());
            return "redirect:/staff/bookings/" + booking.getId();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Ticket not found with code: " + ticketCode);
            return "redirect:/staff/validate";
        }
    }

    @GetMapping("/payments")
    public String listPendingPayments() {
        return "redirect:/staff/bookings?status=AWAITING_CONFIRM";
    }

    @PostMapping("/payments/approve")
    public String approvePayment(@RequestParam Long bookingId,
                                 @RequestParam boolean approved,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes) {
        try {
            bookingService.approvePayment(bookingId, approved, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", 
                    approved ? "Payment approved and ticket confirmed!" : "Payment rejected and booking cancelled.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/payments";
    }

    @GetMapping("/validate")
    public String showValidateForm(Model model) {
        return "staff/validate";
    }

    @PostMapping("/validate")
    public String validateTicket(@RequestParam String ticketCode,
                                 Principal principal,
                                 Model model) {
        try {
            Booking booking = bookingService.validateTicket(ticketCode.trim().toUpperCase(), principal.getName());
            model.addAttribute("booking", booking);
            model.addAttribute("successMessage", "Ticket is valid! Customer checked in successfully.");
        } catch (Exception e) {
            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("ticketCode", ticketCode);
        }
        return "staff/validate";
    }

    @GetMapping("/checkin")
    public String checkinList(@RequestParam(defaultValue = "0") int page, 
                              @RequestParam(required = false) LocalDate date,
                              Model model) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        LocalDateTime startOfDay = targetDate.atStartOfDay();
        LocalDateTime endOfDay = targetDate.atTime(LocalTime.MAX);
        
        Page<Booking> bookings = bookingRepository.findByStatusAndShowtimeDate(
                "CONFIRMED", startOfDay, endOfDay, PageRequest.of(page, 50));
        
        model.addAttribute("bookings", bookings.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", bookings.getTotalPages());
        model.addAttribute("date", targetDate);
        return "staff/checkin";
    }

    @PostMapping("/bookings/{id}/checkin")
    public String checkinBooking(@PathVariable Long id,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes) {
        try {
            Booking booking = bookingRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Booking not found"));
            bookingService.validateTicket(booking.getTicketCode(), principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Khách hàng đã check in thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/bookings/" + id;
    }

    @GetMapping("/profile")
    public String showProfile(Principal principal, Model model) {
        User user = userRepository.findByUsername(principal.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        model.addAttribute("user", user);
        return "staff/profile";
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
        return "redirect:/staff/profile";
    }
}
