package com.ticketbooking.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RouteRequest {

    @NotBlank(message = "Điểm đi không được để trống")
    @Size(max = 100, message = "Điểm đi không được vượt quá 100 ký tự")
    private String origin;

    @NotBlank(message = "Điểm đến không được để trống")
    @Size(max = 100, message = "Điểm đến không được vượt quá 100 ký tự")
    private String destination;

    @NotNull(message = "Thời gian di chuyển không được để trống")
    @Min(value = 1, message = "Thời gian di chuyển phải lớn hơn 0 phút")
    private Integer durationMinutes;
}
