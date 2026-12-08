package com.cinema.movieticket.service.impl;

import com.cinema.movieticket.dto.AddRowDTO;
import com.cinema.movieticket.dto.SeatGenerationDTO;
import com.cinema.movieticket.dto.TheaterDTO;
import com.cinema.movieticket.entity.Seat;
import com.cinema.movieticket.entity.Theater;
import com.cinema.movieticket.repository.SeatRepository;
import com.cinema.movieticket.repository.TheaterRepository;
import com.cinema.movieticket.service.TheaterService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TheaterServiceImpl implements TheaterService {

    private final TheaterRepository theaterRepository;
    private final SeatRepository seatRepository;

    @Override
    public Page<Theater> findAll(Pageable pageable) {
        return theaterRepository.findAll(pageable);
    }

    @Override
    public List<Theater> findAll() {
        return theaterRepository.findAll();
    }

    @Override
    public Theater findById(Long id) {
        return theaterRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid theater Id:" + id));
    }

    @Override
    @Transactional
    public void saveTheater(TheaterDTO dto) {
        Theater theater = new Theater();
        if (dto.getId() != null) {
            theater = findById(dto.getId());
        } else {
            theater.setTotalSeats(0);
        }
        theater.setName(dto.getName());
        theater.setLocation(dto.getLocation());
        theaterRepository.save(theater);
    }

    @Override
    @Transactional
    public void deleteTheater(Long id) {
        theaterRepository.deleteById(id);
    }

    @Override
    public List<Seat> getSeatsByTheaterId(Long theaterId) {
        return seatRepository.findByTheaterId(theaterId);
    }

    @Override
    @Transactional
    public void generateSeats(SeatGenerationDTO dto) {
        Theater theater = findById(dto.getTheaterId());
        
        // Delete existing seats first if regenerating
        seatRepository.deleteByTheaterId(theater.getId());
        
        List<Seat> newSeats = new ArrayList<>();
        char rowChar = 'A';
        
        int normal = dto.getNormalSeats() != null ? dto.getNormalSeats() : 0;
        int vip = dto.getVipSeats() != null ? dto.getVipSeats() : 0;
        int couple = dto.getCoupleSeats() != null ? dto.getCoupleSeats() : 0;

        boolean useBreakdown = (normal + vip + couple) > 0;

        for (int i = 0; i < dto.getNumRows(); i++) {
            String rowName = String.valueOf((char) (rowChar + i));
            if (useBreakdown) {
                newSeats.addAll(buildRowSeats(theater, rowName, normal, vip, couple));
            } else {
                int count = (dto.getSeatsPerRow() != null && dto.getSeatsPerRow() > 0) ? dto.getSeatsPerRow() : 10;
                String seatType = dto.getType() != null ? dto.getType() : "NORMAL";
                for (int j = 1; j <= count; j++) {
                    Seat seat = new Seat();
                    seat.setTheater(theater);
                    seat.setSeatRow(rowName);
                    seat.setSeatNumber(j);
                    seat.setType(seatType);
                    newSeats.add(seat);
                }
            }
        }
        
        seatRepository.saveAll(newSeats);
        
        // Update total seats in theater
        theater.setTotalSeats(newSeats.size());
        theaterRepository.save(theater);
    }

    @Override
    @Transactional
    public void addRow(AddRowDTO dto) {
        Theater theater = findById(dto.getTheaterId());
        String rowName = dto.getRowName().trim().toUpperCase();

        seatRepository.deleteByTheaterIdAndSeatRow(theater.getId(), rowName);

        int normal = dto.getNormalSeats() != null ? dto.getNormalSeats() : 0;
        int vip = dto.getVipSeats() != null ? dto.getVipSeats() : 0;
        int couple = dto.getCoupleSeats() != null ? dto.getCoupleSeats() : 0;

        List<Seat> newRowSeats = buildRowSeats(theater, rowName, normal, vip, couple);
        seatRepository.saveAll(newRowSeats);

        List<Seat> allSeats = seatRepository.findByTheaterId(theater.getId());
        theater.setTotalSeats(allSeats.size());
        theaterRepository.save(theater);
    }

    @Override
    @Transactional
    public void toggleSeatType(Long seatId) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid seat Id:" + seatId));
        String currentType = seat.getType();
        if ("NORMAL".equalsIgnoreCase(currentType)) {
            seat.setType("VIP");
        } else if ("VIP".equalsIgnoreCase(currentType)) {
            seat.setType("COUPLE");
        } else {
            seat.setType("NORMAL");
        }
        seatRepository.save(seat);
    }

    @Override
    @Transactional
    public void deleteRow(Long theaterId, String rowName) {
        Theater theater = findById(theaterId);
        seatRepository.deleteByTheaterIdAndSeatRow(theaterId, rowName.toUpperCase());
        List<Seat> remaining = seatRepository.findByTheaterId(theaterId);
        theater.setTotalSeats(remaining.size());
        theaterRepository.save(theater);
    }

    private List<Seat> buildRowSeats(Theater theater, String rowName, int normalCount, int vipCount, int coupleCount) {
        List<Seat> seats = new ArrayList<>();
        int seatNum = 1;

        for (int i = 0; i < normalCount; i++) {
            Seat seat = new Seat();
            seat.setTheater(theater);
            seat.setSeatRow(rowName);
            seat.setSeatNumber(seatNum++);
            seat.setType("NORMAL");
            seats.add(seat);
        }

        for (int i = 0; i < vipCount; i++) {
            Seat seat = new Seat();
            seat.setTheater(theater);
            seat.setSeatRow(rowName);
            seat.setSeatNumber(seatNum++);
            seat.setType("VIP");
            seats.add(seat);
        }

        for (int i = 0; i < coupleCount; i++) {
            Seat seat = new Seat();
            seat.setTheater(theater);
            seat.setSeatRow(rowName);
            seat.setSeatNumber(seatNum++);
            seat.setType("COUPLE");
            seats.add(seat);
        }

        return seats;
    }

    @Override
    @Transactional
    public void deleteSeatsByTheaterId(Long theaterId) {
        Theater theater = findById(theaterId);
        seatRepository.deleteByTheaterId(theaterId);
        theater.setTotalSeats(0);
        theaterRepository.save(theater);
    }
}
