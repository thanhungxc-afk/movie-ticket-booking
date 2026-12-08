package com.cinema.movieticket.service;

import com.cinema.movieticket.entity.FoodBeverage;
import com.cinema.movieticket.entity.BookingFood;
import com.cinema.movieticket.entity.Booking;

import java.util.List;
import java.util.Map;

public interface FoodBeverageService {
    List<FoodBeverage> getAllActive();
    FoodBeverage getById(Long id);
    List<BookingFood> getFoodByBooking(Long bookingId);
    
    // Add food and beverage items to an existing booking (updates booking total price)
    Booking addFoodToBooking(Long bookingId, Map<Long, Integer> foodQuantities);
    
    // Create a standalone food/beverage booking for walk-in customers
    Booking createStandaloneOrder(Map<Long, Integer> foodQuantities, String staffUsername);
}
