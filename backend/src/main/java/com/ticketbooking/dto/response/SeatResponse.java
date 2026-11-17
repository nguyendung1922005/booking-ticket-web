package com.ticketbooking.dto.response;

import com.ticketbooking.model.enums.SeatStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeatResponse {

    private Long id;
    private String seatNumber;
    private String seatClass;
    private SeatStatus status;
    private Long vehicleId;
    private boolean isAvailable;
}
