package com.cinema.movieticket.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RevenueDTO {
    private String movieTitle;
    private Long totalTickets;
    private BigDecimal totalRevenue;
}
