package com.cinema.movieticket.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddRowDTO {
    private Long theaterId;

    @NotBlank(message = "Row letter is required")
    private String rowName;

    @NotNull(message = "Normal seats count is required")
    @Min(value = 0, message = "Cannot be negative")
    private Integer normalSeats = 0;

    @NotNull(message = "VIP seats count is required")
    @Min(value = 0, message = "Cannot be negative")
    private Integer vipSeats = 0;

    @NotNull(message = "Couple seats count is required")
    @Min(value = 0, message = "Cannot be negative")
    private Integer coupleSeats = 0;
}
