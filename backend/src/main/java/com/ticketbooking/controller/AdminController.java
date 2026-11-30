package com.ticketbooking.controller;

import com.ticketbooking.dto.request.UpdateSeatRequest;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.SeatResponse;
import com.ticketbooking.dto.response.VehicleResponse;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.repository.VehicleRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Thống kê doanh thu và quản lý hệ thống")
public class AdminController {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final VehicleRepository vehicleRepository;
    private final SeatRepository seatRepository;
    private final TripSeatRepository tripSeatRepository;

    @GetMapping("/stats")
    @Operation(summary = "Thống kê doanh thu và vé bán theo khoảng thời gian")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStats(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.atTime(23, 59, 59);
        BigDecimal revenue = bookingRepository.sumRevenueByDateRange(fromDt, toDt);
        Long bookingCount = bookingRepository.countPaidBookings(fromDt, toDt);
        Long ticketCount = ticketRepository.countActiveTicketsByDateRange(fromDt, toDt);
        Map<String, Object> stats = Map.of(
                "from", from.toString(),
                "to", to.toString(),
                "totalRevenue", revenue,
                "paidBookingCount", bookingCount,
                "activeTicketCount", ticketCount
        );
        return ResponseEntity.ok(ApiResponse.ok(stats));
    }

    @GetMapping("/vehicles")
    @Operation(summary = "[ADMIN] Danh sách phương tiện và thống kê hạng ghế")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<VehicleResponse>>> getVehicles() {
        List<VehicleResponse> vehicles = vehicleRepository.findAll().stream()
                .sorted(Comparator.comparing(v -> v.getId()))
                .map(v -> VehicleResponse.builder()
                        .id(v.getId())
                        .name(v.getName())
                        .code(v.getCode())
                        .type(v.getType())
                        .totalSeats(v.getTotalSeats())
                        .standardSeatCount(seatRepository.countByVehicleIdAndSeatType(v.getId(), SeatType.STANDARD))
                        .vipSeatCount(seatRepository.countByVehicleIdAndSeatType(v.getId(), SeatType.VIP))
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok(vehicles));
    }

    @PutMapping("/seats/{seatId}")
    @Operation(summary = "[ADMIN] Cập nhật hạng ghế (STANDARD/VIP) và phụ thu trên sơ đồ phương tiện")
    @Transactional
    public ResponseEntity<ApiResponse<SeatResponse>> updateSeat(
            @PathVariable Long seatId,
            @Valid @RequestBody UpdateSeatRequest request) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ghế"));

        seat.setSeatType(request.getSeatType());
        seat.setExtraPrice(request.getExtraPrice());
        Seat saved = seatRepository.save(seat);

        // Đồng bộ giá cho các ghế chưa đặt (AVAILABLE / HOLDING hết hạn) trên chuyến SCHEDULED
        LocalDateTime now = LocalDateTime.now();
        List<TripSeat> linkedTripSeats = tripSeatRepository.findModifiableBySeatId(seatId);
        for (TripSeat ts : linkedTripSeats) {
            boolean activeHold = ts.getStatus() == TripSeatStatus.HOLDING
                    && ts.getLockedUntil() != null
                    && !ts.getLockedUntil().isBefore(now);
            if (!activeHold && ts.getTrip().getStatus() == TripStatus.SCHEDULED) {
                ts.setFinalPrice(ts.getTrip().getBasePrice().add(saved.getExtraPrice()));
                tripSeatRepository.save(ts);
            }
        }

        SeatResponse response = SeatResponse.builder()
                .id(saved.getId())
                .vehicleId(saved.getVehicle().getId())
                .seatNumber(saved.getSeatNumber())
                .seatType(saved.getSeatType().name())
                .rowIndex(saved.getRowIndex())
                .colIndex(saved.getColIndex())
                .extraPrice(saved.getExtraPrice())
                .build();
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật cấu hình ghế", response));
    }
}
