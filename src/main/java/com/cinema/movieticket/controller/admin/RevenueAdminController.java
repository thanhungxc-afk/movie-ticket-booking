package com.cinema.movieticket.controller.admin;

import com.cinema.movieticket.dto.RevenueDTO;
import com.cinema.movieticket.service.RevenueService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/admin/revenue")
@RequiredArgsConstructor
public class RevenueAdminController {

    private final RevenueService revenueService;

    @GetMapping
    public String viewRevenue(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
                              @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
                              Model model) {
        
        if (startDate == null) {
            startDate = LocalDate.now().minusDays(30);
        }
        if (endDate == null) {
            endDate = LocalDate.now();
        }

        List<RevenueDTO> revenueStats = revenueService.getRevenueStats(startDate, endDate);
        
        model.addAttribute("revenueStats", revenueStats);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        
        return "admin/revenue/index";
    }
}
