package com.cinema.movieticket.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "booking_foods")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingFood {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "food_beverage_id", nullable = false)
    private FoodBeverage foodBeverage;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price; // Price at which it was sold

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
