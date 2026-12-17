package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.SeatType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateSeatRequest {
    @NotNull(message = "Loại ghế không được để trống")
    private SeatType seatType;

    @NotNull(message = "Phụ thu ghế không được để trống")
    @DecimalMin(value = "0.0", inclusive = true, message = "Phụ thu ghế không được âm")
    private BigDecimal extraPrice;
}
