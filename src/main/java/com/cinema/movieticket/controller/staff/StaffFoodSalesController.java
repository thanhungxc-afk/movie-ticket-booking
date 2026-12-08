package com.cinema.movieticket.controller.staff;

import com.cinema.movieticket.entity.Booking;
import com.cinema.movieticket.entity.FoodBeverage;
import com.cinema.movieticket.service.BookingService;
import com.cinema.movieticket.service.FoodBeverageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/staff/food-sales")
@RequiredArgsConstructor
public class StaffFoodSalesController {

    private final FoodBeverageService foodBeverageService;
    private final BookingService bookingService;

    @GetMapping
    public String showFoodSales(Model model) {
        List<FoodBeverage> foods = foodBeverageService.getAllActive();
        List<Booking> bookings = bookingService.getActiveMovieBookings();
        model.addAttribute("foods", foods);
        model.addAttribute("bookings", bookings);
        return "staff/food-sales";
    }

    @PostMapping("/add-to-booking")
    public String addFoodToBooking(@RequestParam String ticketCode,
                                   @RequestParam Map<String, String> allRequestParams,
                                   RedirectAttributes redirectAttributes) {
        try {
            Booking booking = bookingService.findByTicketCode(ticketCode.trim().toUpperCase());
            
            if (booking.getValidatedAt() != null) {
                throw new IllegalArgumentException("Vé này đã check-in (được sử dụng). Không thể thêm dịch vụ đồ ăn nước uống!");
            }
            if ("CANCELLED".equals(booking.getStatus())) {
                throw new IllegalArgumentException("Vé này đã bị hủy. Không thể thêm dịch vụ!");
            }
            
            Map<Long, Integer> foodQuantities = new HashMap<>();
            for (Map.Entry<String, String> entry : allRequestParams.entrySet()) {
                if (entry.getKey().startsWith("qty_")) {
                    Long foodId = Long.parseLong(entry.getKey().substring(4));
                    int qty = Integer.parseInt(entry.getValue());
                    if (qty > 0) {
                        foodQuantities.put(foodId, qty);
                    }
                }
            }

            if (foodQuantities.isEmpty()) {
                throw new IllegalArgumentException("No food or beverage items selected.");
            }

            Booking updatedBooking = foodBeverageService.addFoodToBooking(booking.getId(), foodQuantities);
            redirectAttributes.addFlashAttribute("successMessage", "F&B items added to booking " + ticketCode + " successfully! New total price: " + updatedBooking.getTotalPrice() + " VND");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/food-sales";
    }

    @PostMapping("/standalone")
    public String standaloneOrder(@RequestParam Map<String, String> allRequestParams,
                                  Principal principal,
                                  RedirectAttributes redirectAttributes) {
        try {
            Map<Long, Integer> foodQuantities = new HashMap<>();
            for (Map.Entry<String, String> entry : allRequestParams.entrySet()) {
                if (entry.getKey().startsWith("qty_")) {
                    Long foodId = Long.parseLong(entry.getKey().substring(4));
                    int qty = Integer.parseInt(entry.getValue());
                    if (qty > 0) {
                        foodQuantities.put(foodId, qty);
                    }
                }
            }

            if (foodQuantities.isEmpty()) {
                throw new IllegalArgumentException("No food or beverage items selected.");
            }

            Booking booking = foodBeverageService.createStandaloneOrder(foodQuantities, principal.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Standalone F&B order created successfully! Invoice: " + booking.getTicketCode() + ". Total: " + booking.getTotalPrice() + " VND");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/staff/food-sales";
    }
}
