package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.dto.RevenueDTO;
import com.cinema.movieticket.repository.BookingRepository;
import com.cinema.movieticket.service.RevenueService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RevenueServiceImpl implements RevenueService {

    private final BookingRepository bookingRepository;

    @Override
    public List<RevenueDTO> getRevenueStats(LocalDate startDate, LocalDate endDate) {
        LocalDateTime start = startDate != null ? startDate.atStartOfDay() : LocalDateTime.now().minusDays(30);
        LocalDateTime end = endDate != null ? endDate.atTime(LocalTime.MAX) : LocalDateTime.now();

        List<Object[]> results = bookingRepository.getRevenueByMovie(start, end);

        return results.stream().map(obj -> new RevenueDTO(
                (String) obj[0],
                ((Number) obj[1]).longValue(),
                (BigDecimal) obj[2]
        )).collect(Collectors.toList());
    }
}
