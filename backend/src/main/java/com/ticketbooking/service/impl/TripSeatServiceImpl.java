package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.User;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.repository.UserRepository;
import com.ticketbooking.service.TripSeatService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TripSeatServiceImpl implements TripSeatService {

    private final TripSeatRepository tripSeatRepository;
    private final UserRepository userRepository;

    @Override
    public List<TripSeatResponse> getSeatsByTrip(Long tripId) {
        return tripSeatRepository.findByTripId(tripId)
                .stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<TripSeatResponse> holdSeats(Long userId, HoldSeatsRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
        List<TripSeat> seats = tripSeatRepository.findAllByIds(request.getTripSeatIds());
        LocalDateTime holdUntil = LocalDateTime.now().plusMinutes(10);
        for (TripSeat ts : seats) {
            TripSeat locked = tripSeatRepository.findByIdWithLock(ts.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ghế không tồn tại"));
            if (locked.getStatus() != TripSeatStatus.AVAILABLE) {
                throw new BadRequestException("Ghế " + ts.getSeat().getSeatNumber() + " không còn trống");
            }
            locked.setStatus(TripSeatStatus.HOLDING);
            locked.setLockedByUser(user);
            locked.setLockedUntil(holdUntil);
            tripSeatRepository.save(locked);
        }
        return seats.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void releaseSeats(Long userId, List<Long> tripSeatIds) {
        List<TripSeat> seats = tripSeatRepository.findAllByIds(tripSeatIds);
        for (TripSeat ts : seats) {
            if (ts.getLockedByUser() != null && ts.getLockedByUser().getId().equals(userId)) {
                ts.setStatus(TripSeatStatus.AVAILABLE);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
                tripSeatRepository.save(ts);
            }
        }
    }

    @Override
    @Transactional
    @Scheduled(fixedRate = 60000) // chạy mỗi phút
    public void releaseExpiredHolds() {
        List<TripSeat> expired = tripSeatRepository.findExpiredHolds(LocalDateTime.now());
        for (TripSeat ts : expired) {
            ts.setStatus(TripSeatStatus.AVAILABLE);
            ts.setLockedByUser(null);
            ts.setLockedUntil(null);
        }
        tripSeatRepository.saveAll(expired);
    }

    private TripSeatResponse toResponse(TripSeat ts) {
        return TripSeatResponse.builder()
                .id(ts.getId())
                .seatId(ts.getSeat().getId())
                .seatNumber(ts.getSeat().getSeatNumber())
                .seatType(ts.getSeat().getSeatType())
                .rowIndex(ts.getSeat().getRowIndex())
                .colIndex(ts.getSeat().getColIndex())
                .extraPrice(ts.getSeat().getExtraPrice())
                .finalPrice(ts.getFinalPrice())
                .status(ts.getStatus())
                .lockedByUserEmail(ts.getLockedByUser() != null ? ts.getLockedByUser().getEmail() : null)
                .build();
    }
}
