package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.VehicleRequest;
import com.ticketbooking.dto.response.VehicleResponse;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.Vehicle;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.VehicleType;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.repository.VehicleRepository;
import com.ticketbooking.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;
    private final SeatRepository seatRepository;
    private final TripRepository tripRepository;

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getAllVehicles() {
        return vehicleRepository.findAll().stream()
                .sorted(Comparator.comparing(Vehicle::getId))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponse getVehicleById(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phương tiện"));
        return toResponse(vehicle);
    }

    @Override
    @Transactional
    public VehicleResponse createVehicle(VehicleRequest request) {
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (vehicleRepository.findByCodeIgnoreCase(code).isPresent()) {
            throw new ConflictException("Mã phương tiện " + code + " đã tồn tại");
        }

        Vehicle vehicle = Vehicle.builder()
                .name(request.getName().trim())
                .code(code)
                .type(request.getType())
                .totalSeats(request.getTotalSeats())
                .build();
        Vehicle saved = vehicleRepository.save(vehicle);

        List<Seat> generatedSeats = buildSeatLayout(saved, request);
        seatRepository.saveAll(generatedSeats);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public VehicleResponse updateVehicle(Long id, VehicleRequest request) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phương tiện"));

        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        vehicleRepository.findByCodeIgnoreCase(code)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("Mã phương tiện " + code + " đã tồn tại");
                });

        boolean totalSeatsChanged = !vehicle.getTotalSeats().equals(request.getTotalSeats());
        boolean hasTrips = tripRepository.existsByVehicleId(id);
        if (totalSeatsChanged && hasTrips) {
            throw new ConflictException("Không thể thay đổi tổng số ghế khi phương tiện đã được gán cho chuyến đi");
        }

        vehicle.setName(request.getName().trim());
        vehicle.setCode(code);
        vehicle.setType(request.getType());
        vehicle.setTotalSeats(request.getTotalSeats());
        Vehicle saved = vehicleRepository.save(vehicle);

        if (totalSeatsChanged) {
            seatRepository.deleteByVehicleId(id);
            seatRepository.flush();
            seatRepository.saveAll(buildSeatLayout(saved, request));
        }

        return toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteVehicle(Long id) {
        if (!vehicleRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy phương tiện");
        }
        if (tripRepository.existsByVehicleId(id)) {
            throw new ConflictException("Không thể xóa phương tiện đang được gắn với chuyến đi");
        }
        vehicleRepository.deleteById(id);
    }

    private List<Seat> buildSeatLayout(Vehicle vehicle, VehicleRequest request) {
        int total = request.getTotalSeats();
        int cols = request.getColumns() != null ? request.getColumns() : (total < 4 ? total : 4);
        int vipRows = request.getVipRows() != null ? request.getVipRows() : 0;
        BigDecimal vipExtra = request.getVipExtraPrice() != null ? request.getVipExtraPrice() : BigDecimal.ZERO;

        List<Seat> seats = new ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            int rowIdx = i / cols;
            int colIdx = i % cols;
            boolean isVip = rowIdx < vipRows;

            String seatNumber = formatSeatNumber(vehicle.getType(), rowIdx, colIdx);
            seats.add(Seat.builder()
                    .vehicle(vehicle)
                    .seatNumber(seatNumber)
                    .seatType(isVip ? SeatType.VIP : SeatType.STANDARD)
                    .rowIndex(rowIdx)
                    .colIndex(colIdx)
                    .extraPrice(isVip ? vipExtra : BigDecimal.ZERO)
                    .build());
        }
        return seats;
    }

    private String formatSeatNumber(VehicleType type, int rowIdx, int colIdx) {
        if (type == VehicleType.FLIGHT) {
            String rowPrefix = rowIdx < 26
                    ? String.valueOf((char) ('A' + rowIdx))
                    : "R" + (rowIdx + 1);
            return rowPrefix + (colIdx + 1);
        }
        String rowPrefix = String.format("%02d", rowIdx + 1);
        String colSuffix = colIdx < 26
                ? String.valueOf((char) ('A' + colIdx))
                : String.valueOf(colIdx + 1);
        return rowPrefix + colSuffix;
    }

    private VehicleResponse toResponse(Vehicle v) {
        return VehicleResponse.builder()
                .id(v.getId())
                .name(v.getName())
                .code(v.getCode())
                .type(v.getType())
                .totalSeats(v.getTotalSeats())
                .standardSeatCount(seatRepository.countByVehicleIdAndSeatType(v.getId(), SeatType.STANDARD))
                .vipSeatCount(seatRepository.countByVehicleIdAndSeatType(v.getId(), SeatType.VIP))
                .tripCount(tripRepository.countByVehicleId(v.getId()))
                .build();
    }
}
