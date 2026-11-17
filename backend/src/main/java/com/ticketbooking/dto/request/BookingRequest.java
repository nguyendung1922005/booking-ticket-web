package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingRequest {

    @NotNull(message = "Trip ID is required")
    private Long tripId;

    @NotEmpty(message = "At least one seat must be selected")
    private List<Long> seatIds;

    @NotEmpty(message = "Passenger details must be provided")
    @Valid
    private List<PassengerDetail> passengers;

    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PassengerDetail {
        private String name;
        private String idCard;
        private Long seatId;
    }
}
