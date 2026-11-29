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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TripSeatServiceImpl implements TripSeatService {

    private final TripSeatRepository tripSeatRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TripSeatResponse> getSeatsByTrip(Long tripId) {
        LocalDateTime now = LocalDateTime.now();
        return tripSeatRepository.findByTripId(tripId)
                .stream()
                .sorted(Comparator
                        .comparingInt((TripSeat ts) -> ts.getSeat().getRowIndex())
                        .thenComparingInt(ts -> ts.getSeat().getColIndex()))
                .map(ts -> toResponse(ts, now))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<TripSeatResponse> holdSeats(Long userId, HoldSeatsRequest request) {
        if (request == null || request.getTripSeatIds() == null || request.getTripSeatIds().isEmpty()) {
            throw new BadRequestException("Vui lòng chọn ít nhất một ghế");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        List<Long> sortedIds = request.getTripSeatIds().stream()
                .distinct()
                .sorted()
                .toList();

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime holdUntil = now.plusMinutes(10);
        List<TripSeat> updatedSeats = new ArrayList<>();

        for (Long tripSeatId : sortedIds) {
            TripSeat locked = tripSeatRepository.findByIdWithLock(tripSeatId)
                    .orElseThrow(() -> new ResourceNotFoundException("Ghế không tồn tại"));
            boolean isExpiredHold = locked.getStatus() == TripSeatStatus.HOLDING
                    && locked.getLockedUntil() != null
                    && locked.getLockedUntil().isBefore(now);

            if (locked.getStatus() != TripSeatStatus.AVAILABLE && !isExpiredHold) {
                throw new BadRequestException("Ghế " + locked.getSeat().getSeatNumber() + " không còn trống");
            }
            locked.setStatus(TripSeatStatus.HOLDING);
            locked.setLockedByUser(user);
            locked.setLockedUntil(holdUntil);
            updatedSeats.add(tripSeatRepository.save(locked));
        }
        return updatedSeats.stream().map(ts -> toResponse(ts, now)).collect(Collectors.toList());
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

    private TripSeatResponse toResponse(TripSeat ts, LocalDateTime now) {
        boolean isExpiredHold = ts.getStatus() == TripSeatStatus.HOLDING
                && ts.getLockedUntil() != null
                && ts.getLockedUntil().isBefore(now);
        TripSeatStatus effectiveStatus = isExpiredHold ? TripSeatStatus.AVAILABLE : ts.getStatus();
        String lockedEmail = (!isExpiredHold && ts.getLockedByUser() != null)
                ? ts.getLockedByUser().getEmail()
                : null;

        return TripSeatResponse.builder()
                .id(ts.getId())
                .seatId(ts.getSeat().getId())
                .seatNumber(ts.getSeat().getSeatNumber())
                .seatType(ts.getSeat().getSeatType())
                .rowIndex(ts.getSeat().getRowIndex())
                .colIndex(ts.getSeat().getColIndex())
                .extraPrice(ts.getSeat().getExtraPrice())
                .finalPrice(ts.getFinalPrice())
                .status(effectiveStatus)
                .lockedByUserEmail(lockedEmail)
                .build();
    }
}
