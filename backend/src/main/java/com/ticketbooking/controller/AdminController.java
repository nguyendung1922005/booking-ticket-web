package com.ticketbooking.controller;

import com.ticketbooking.dto.request.RouteRequest;
import com.ticketbooking.dto.request.TripRequest;
import com.ticketbooking.dto.request.UpdateSeatRequest;
import com.ticketbooking.dto.request.VehicleRequest;
import com.ticketbooking.dto.response.AdminTransactionResponse;
import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.BookingResponse;
import com.ticketbooking.dto.response.RouteResponse;
import com.ticketbooking.dto.response.SeatResponse;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.dto.response.VehicleResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentTransactionRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.BookingService;
import com.ticketbooking.service.RouteService;
import com.ticketbooking.service.TripService;
import com.ticketbooking.service.VehicleService;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Thống kê doanh thu và quản lý hệ thống")
public class AdminController {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SeatRepository seatRepository;
    private final TripSeatRepository tripSeatRepository;
    private final RouteService routeService;
    private final VehicleService vehicleService;
    private final TripService tripService;
    private final BookingService bookingService;

    @GetMapping("/stats")
    @Operation(summary = "Thống kê doanh thu và vé bán theo khoảng thời gian")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStats(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (from.isAfter(to)) {
            throw new BadRequestException("Ngày bắt đầu không được sau ngày kết thúc");
        }
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.atTime(23, 59, 59);

        BigDecimal revenue = bookingRepository.sumRevenueByDateRange(fromDt, toDt);
        Long bookingCount = bookingRepository.countPaidBookings(fromDt, toDt);
        Long ticketCount = ticketRepository.countActiveTicketsByDateRange(fromDt, toDt);
        Long pendingBookingCount = bookingRepository.countByStatusAndDateRange(BookingStatus.PENDING, fromDt, toDt);
        Long cancelledBookingCount = bookingRepository.countByStatusAndDateRange(BookingStatus.CANCELLED, fromDt, toDt);
        Long expiredBookingCount = bookingRepository.countByStatusAndDateRange(BookingStatus.EXPIRED, fromDt, toDt);
        Long cancelledTicketCount = ticketRepository.countCancelledTicketsByDateRange(fromDt, toDt);

        List<Booking> paidBookings = bookingRepository.findPaidBookingsInRange(fromDt, toDt);

        BigDecimal flightRevenue = BigDecimal.ZERO;
        long flightBookings = 0;
        BigDecimal busRevenue = BigDecimal.ZERO;
        long busBookings = 0;

        Map<LocalDate, BigDecimal> dailyRevenue = new TreeMap<>();
        Map<LocalDate, Long> dailyBookingCount = new TreeMap<>();

        for (Booking b : paidBookings) {
            BigDecimal amount = b.getTotalAmount() != null ? b.getTotalAmount() : BigDecimal.ZERO;
            VehicleType type = b.getTrip().getVehicle().getType();
            if (type == VehicleType.FLIGHT) {
                flightRevenue = flightRevenue.add(amount);
                flightBookings++;
            } else if (type == VehicleType.BUS) {
                busRevenue = busRevenue.add(amount);
                busBookings++;
            }
            if (b.getCreatedAt() != null) {
                LocalDate day = b.getCreatedAt().toLocalDate();
                dailyRevenue.merge(day, amount, BigDecimal::add);
                dailyBookingCount.merge(day, 1L, Long::sum);
            }
        }

        List<Map<String, Object>> dailyStats = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal> entry : dailyRevenue.entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", entry.getKey().toString());
            row.put("revenue", entry.getValue());
            row.put("bookingCount", dailyBookingCount.getOrDefault(entry.getKey(), 0L));
            dailyStats.add(row);
        }

        Map<String, Object> revenueByVehicleType = new LinkedHashMap<>();
        revenueByVehicleType.put("FLIGHT", Map.of("revenue", flightRevenue, "bookingCount", flightBookings));
        revenueByVehicleType.put("BUS", Map.of("revenue", busRevenue, "bookingCount", busBookings));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("from", from.toString());
        stats.put("to", to.toString());
        stats.put("totalRevenue", revenue);
        stats.put("paidBookingCount", bookingCount);
        stats.put("activeTicketCount", ticketCount);
        stats.put("pendingBookingCount", pendingBookingCount);
        stats.put("cancelledBookingCount", cancelledBookingCount);
        stats.put("expiredBookingCount", expiredBookingCount);
        stats.put("cancelledTicketCount", cancelledTicketCount);
        stats.put("revenueByVehicleType", revenueByVehicleType);
        stats.put("dailyStats", dailyStats);

        return ResponseEntity.ok(ApiResponse.ok(stats));
    }

    @GetMapping("/bookings")
    @Operation(summary = "[ADMIN] Danh sách đơn đặt vé trên hệ thống")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getAllBookings(
            @RequestParam(required = false) BookingStatus status) {
        return ResponseEntity.ok(ApiResponse.ok(bookingService.getAllBookings(status)));
    }

    @GetMapping("/payments")
    @Operation(summary = "[ADMIN] Danh sách giao dịch thanh toán")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AdminTransactionResponse>>> getPayments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        List<PaymentTransaction> transactions;
        if (from != null && to != null) {
            if (from.isAfter(to)) {
                throw new BadRequestException("Ngày bắt đầu không được sau ngày kết thúc");
            }
            transactions = paymentTransactionRepository.findByDateRangeWithDetailsOrderByCreatedAtDesc(
                    from.atStartOfDay(), to.atTime(23, 59, 59));
        } else {
            transactions = paymentTransactionRepository.findAllWithDetailsOrderByCreatedAtDesc();
        }

        List<AdminTransactionResponse> result = transactions.stream().map(tx -> {
            Booking b = tx.getBooking();
            long activeTickets = ticketRepository.findByBookingId(b.getId()).stream()
                    .filter(t -> t.getStatus() == TicketStatus.ACTIVE)
                    .count();
            return AdminTransactionResponse.builder()
                    .paymentId(tx.getId())
                    .bookingId(b.getId())
                    .bookingCode(b.getBookingCode())
                    .transactionRef(tx.getTransactionRef())
                    .userFullName(b.getUser().getFullName())
                    .userEmail(b.getUser().getEmail())
                    .origin(b.getTrip().getRoute().getOrigin())
                    .destination(b.getTrip().getRoute().getDestination())
                    .vehicleType(b.getTrip().getVehicle().getType())
                    .vehicleCode(b.getTrip().getVehicle().getCode())
                    .departureTime(b.getTrip().getDepartureTime())
                    .amount(tx.getAmount())
                    .paymentMethod(tx.getPaymentMethod())
                    .paymentStatus(tx.getStatus())
                    .bookingStatus(b.getStatus())
                    .activeTicketCount(activeTickets)
                    .paidAt(tx.getPaidAt())
                    .createdAt(tx.getCreatedAt())
                    .build();
        }).toList();

        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    // ===== ROUTE CRUD =====

    @GetMapping("/routes")
    @Operation(summary = "[ADMIN] Danh sách tuyến đường")
    public ResponseEntity<ApiResponse<List<RouteResponse>>> getRoutes() {
        return ResponseEntity.ok(ApiResponse.ok(routeService.getAllRoutes()));
    }

    @GetMapping("/routes/{id}")
    @Operation(summary = "[ADMIN] Chi tiết tuyến đường")
    public ResponseEntity<ApiResponse<RouteResponse>> getRouteById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(routeService.getRouteById(id)));
    }

    @PostMapping("/routes")
    @Operation(summary = "[ADMIN] Tạo tuyến đường mới")
    public ResponseEntity<ApiResponse<RouteResponse>> createRoute(@Valid @RequestBody RouteRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo tuyến đường mới", routeService.createRoute(request)));
    }

    @PutMapping("/routes/{id}")
    @Operation(summary = "[ADMIN] Cập nhật tuyến đường")
    public ResponseEntity<ApiResponse<RouteResponse>> updateRoute(
            @PathVariable Long id,
            @Valid @RequestBody RouteRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật tuyến đường", routeService.updateRoute(id, request)));
    }

    @DeleteMapping("/routes/{id}")
    @Operation(summary = "[ADMIN] Xóa tuyến đường")
    public ResponseEntity<ApiResponse<Void>> deleteRoute(@PathVariable Long id) {
        routeService.deleteRoute(id);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa tuyến đường", null));
    }

    // ===== VEHICLE CRUD =====

    @GetMapping("/vehicles")
    @Operation(summary = "[ADMIN] Danh sách phương tiện và thống kê hạng ghế")
    public ResponseEntity<ApiResponse<List<VehicleResponse>>> getVehicles() {
        return ResponseEntity.ok(ApiResponse.ok(vehicleService.getAllVehicles()));
    }

    @GetMapping("/vehicles/{id}")
    @Operation(summary = "[ADMIN] Chi tiết phương tiện")
    public ResponseEntity<ApiResponse<VehicleResponse>> getVehicleById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(vehicleService.getVehicleById(id)));
    }

    @PostMapping("/vehicles")
    @Operation(summary = "[ADMIN] Tạo phương tiện mới và tự động sinh sơ đồ ghế")
    public ResponseEntity<ApiResponse<VehicleResponse>> createVehicle(@Valid @RequestBody VehicleRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo phương tiện mới", vehicleService.createVehicle(request)));
    }

    @PutMapping("/vehicles/{id}")
    @Operation(summary = "[ADMIN] Cập nhật thông tin phương tiện")
    public ResponseEntity<ApiResponse<VehicleResponse>> updateVehicle(
            @PathVariable Long id,
            @Valid @RequestBody VehicleRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật phương tiện", vehicleService.updateVehicle(id, request)));
    }

    @DeleteMapping("/vehicles/{id}")
    @Operation(summary = "[ADMIN] Xóa phương tiện")
    public ResponseEntity<ApiResponse<Void>> deleteVehicle(@PathVariable Long id) {
        vehicleService.deleteVehicle(id);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa phương tiện", null));
    }

    // ===== TRIP CRUD =====

    @GetMapping("/trips")
    @Operation(summary = "[ADMIN] Danh sách tất cả chuyến đi")
    public ResponseEntity<ApiResponse<List<TripResponse>>> getAdminTrips() {
        return ResponseEntity.ok(ApiResponse.ok(tripService.getAllTrips()));
    }

    @PostMapping("/trips")
    @Operation(summary = "[ADMIN] Tạo chuyến đi mới")
    public ResponseEntity<ApiResponse<TripResponse>> createAdminTrip(@Valid @RequestBody TripRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã tạo chuyến đi mới", tripService.createTrip(request)));
    }

    @PutMapping("/trips/{id}")
    @Operation(summary = "[ADMIN] Cập nhật chuyến đi")
    public ResponseEntity<ApiResponse<TripResponse>> updateAdminTrip(
            @PathVariable Long id,
            @Valid @RequestBody TripRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Đã cập nhật chuyến đi", tripService.updateTrip(id, request)));
    }

    @DeleteMapping("/trips/{id}")
    @Operation(summary = "[ADMIN] Xóa chuyến đi")
    public ResponseEntity<ApiResponse<Void>> deleteAdminTrip(@PathVariable Long id) {
        tripService.deleteTrip(id);
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa chuyến đi", null));
    }

    // ===== SEAT CONFIG =====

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
