package com.cinema.movieticket.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SeatGenerationDTO {
    private Long theaterId;

    @NotNull(message = "Number of rows is required")
    @Min(value = 1, message = "At least 1 row")
    private Integer numRows = 1;

    @Min(value = 0, message = "Cannot be negative")
    private Integer normalSeats = 0;

    @Min(value = 0, message = "Cannot be negative")
    private Integer vipSeats = 0;

    @Min(value = 0, message = "Cannot be negative")
    private Integer coupleSeats = 0;

    private Integer seatsPerRow;

    private String type = "NORMAL";
}
