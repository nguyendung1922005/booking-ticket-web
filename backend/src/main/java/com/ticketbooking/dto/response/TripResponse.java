package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.TripType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripResponse {

    private Long id;
    private String tripNumber;
    private TripType tripType;
    private Long routeId;
    private String origin;
    private String destination;
    private Integer durationMinutes;
    private Long vehicleId;
    private String vehicleName;
    private String vehicleCode;
    private LocalDateTime departureTime;
    private LocalDateTime arrivalTime;
    private BigDecimal basePrice;
    private String status;
    private Integer availableSeats;
    private Integer totalSeats;
}
