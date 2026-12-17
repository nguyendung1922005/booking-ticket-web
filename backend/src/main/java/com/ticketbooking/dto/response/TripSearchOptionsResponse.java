package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.VehicleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripSearchOptionsResponse {
    private List<String> origins;
    private List<String> destinations;
    private List<PopularRouteOption> popularRoutes;
    private List<VehicleOption> vehicles;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private Integer minDurationMinutes;
    private Integer maxDurationMinutes;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PopularRouteOption {
        private String origin;
        private String destination;
        private Integer durationMinutes;
        private long tripCount;
        private BigDecimal minPrice;
        private List<VehicleType> vehicleTypes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleOption {
        private Long id;
        private String name;
        private String code;
        private VehicleType type;
        private Integer totalSeats;
    }
}
