package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.VehicleType;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class VehicleResponse {
    private Long id;
    private String name;
    private String code;
    private VehicleType type;
    private Integer totalSeats;
    private long standardSeatCount;
    private long vipSeatCount;
    private long tripCount;
}
