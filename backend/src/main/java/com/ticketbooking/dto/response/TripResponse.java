package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripResponse {
    private Long id;
    private String origin;
    private String destination;
    private Integer durationMinutes;
    private LocalDateTime departureTime;
    private LocalDateTime arrivalTime;
    private BigDecimal basePrice;
    private TripStatus status;
    private VehicleType vehicleType;
    private String vehicleName;
    private String vehicleCode;
    private Long vehicleId;
    private Long routeId;
    private int availableSeats;
    private int availableStandardSeats;
    private int availableVipSeats;
    private BigDecimal minSeatPrice;
    private BigDecimal maxSeatPrice;
    private int totalSeats;
}
