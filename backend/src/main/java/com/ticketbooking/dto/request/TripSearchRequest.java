package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class TripSearchRequest {
    private String origin;
    private String destination;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate departureDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate departureDateFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate departureDateTo;

    private VehicleType vehicleType;
    private Double minPrice;
    private Double maxPrice;

    /**
     * Khung giờ khởi hành: EARLY_MORNING (00-06), MORNING (06-12), AFTERNOON (12-18), EVENING (18-24).
     */
    private List<String> departureTimeSlots;

    private Integer minAvailableSeats;
    private SeatType seatType;
    private Integer maxDurationMinutes;
    private String keyword;
    private String vehicleCode;
    private TripStatus status;
    private Boolean includeAllStatuses;

    /**
     * Sắp xếp theo: departureTime (mặc định), arrivalTime, price, duration, availableSeats.
     */
    private String sortBy;

    /**
     * Hướng sắp xếp: asc (mặc định), desc.
     */
    private String sortDir;

    private Integer page;
    private Integer size;
}
