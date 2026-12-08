package com.cinema.movieticket.service;

import com.cinema.movieticket.dto.RevenueDTO;

import java.time.LocalDate;
import java.util.List;

public interface RevenueService {
    List<RevenueDTO> getRevenueStats(LocalDate startDate, LocalDate endDate);
}
