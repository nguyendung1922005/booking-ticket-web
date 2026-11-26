package com.ticketbooking.dto.response;

import lombok.*;
import java.math.BigDecimal;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SeatResponse {
    private Long id;
    private Long vehicleId;
    private String seatNumber;
    private String seatType;
    private Integer rowIndex;
    private Integer colIndex;
    private BigDecimal extraPrice;
}
