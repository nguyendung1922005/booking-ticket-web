package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.VehicleType;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TripSearchRequest {
    private String origin;
    private String destination;
    private LocalDate departureDate;
    private VehicleType vehicleType;
    private Double minPrice;
    private Double maxPrice;
}
