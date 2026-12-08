package com.cinema.movieticket.repository;

import com.cinema.movieticket.entity.FoodBeverage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FoodBeverageRepository extends JpaRepository<FoodBeverage, Long> {
    List<FoodBeverage> findByStatus(String status);
}
