package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.SeatResponse;
import com.ticketbooking.repository.SeatRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/seats")
@RequiredArgsConstructor
@Tag(name = "Seats", description = "Cấu hình ghế của phương tiện")
public class SeatController {

    private final SeatRepository seatRepository;

    @GetMapping("/vehicle/{vehicleId}")
    @Operation(summary = "Lấy danh sách ghế theo phương tiện")
    public ResponseEntity<ApiResponse<List<SeatResponse>>> getSeatsByVehicle(@PathVariable Long vehicleId) {
        List<SeatResponse> seats = seatRepository.findByVehicleIdOrderByRowIndexAscColIndexAsc(vehicleId).stream()
                .map(s -> SeatResponse.builder()
                        .id(s.getId()).vehicleId(s.getVehicle().getId())
                        .seatNumber(s.getSeatNumber()).seatType(s.getSeatType().name())
                        .rowIndex(s.getRowIndex()).colIndex(s.getColIndex())
                        .extraPrice(s.getExtraPrice()).build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.ok(seats));
    }
}
