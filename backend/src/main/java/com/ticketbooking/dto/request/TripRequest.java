package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.TripStatus;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TripRequest {

    private Long routeId;
    private Long vehicleId;

    // Hỗ trợ tương thích ngược khi client gửi object lồng { route: { id }, vehicle: { id } }
    private IdRef route;
    private IdRef vehicle;

    private LocalDateTime departureTime;
    private LocalDateTime arrivalTime;

    @DecimalMin(value = "0.0", inclusive = true, message = "Giá cơ bản không được âm")
    private BigDecimal basePrice;

    private TripStatus status;

    public Long resolveRouteId() {
        if (routeId != null) {
            return routeId;
        }
        return route != null ? route.getId() : null;
    }

    public Long resolveVehicleId() {
        if (vehicleId != null) {
            return vehicleId;
        }
        return vehicle != null ? vehicle.getId() : null;
    }

    @Data
    public static class IdRef {
        private Long id;
    }
}
