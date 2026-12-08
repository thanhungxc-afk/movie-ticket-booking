package com.cinema.movieticket.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TheaterDTO {
    private Long id;

    @NotBlank(message = "Theater name is required")
    private String name;

    @NotBlank(message = "Location is required")
    private String location;
    
    private Integer totalSeats;
}
