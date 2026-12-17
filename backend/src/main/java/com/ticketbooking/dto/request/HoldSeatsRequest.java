package com.ticketbooking.dto.request;

import lombok.Data;
import java.util.List;

@Data
public class HoldSeatsRequest {
    private Long tripId;
    private List<Long> tripSeatIds;
    private List<Long> seatIds;
}
