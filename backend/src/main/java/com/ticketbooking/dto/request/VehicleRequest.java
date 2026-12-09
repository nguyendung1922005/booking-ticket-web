package com.ticketbooking.dto.request;

import com.ticketbooking.model.enums.VehicleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class VehicleRequest {

    @NotBlank(message = "Tên phương tiện không được để trống")
    @Size(max = 100, message = "Tên phương tiện không được vượt quá 100 ký tự")
    private String name;

    @NotBlank(message = "Mã phương tiện không được để trống")
    @Size(max = 20, message = "Mã phương tiện không được vượt quá 20 ký tự")
    private String code;

    @NotNull(message = "Loại phương tiện không được để trống")
    private VehicleType type;

    @NotNull(message = "Tổng số ghế không được để trống")
    @Min(value = 1, message = "Tổng số ghế phải ít nhất 1")
    @Max(value = 200, message = "Tổng số ghế tối đa 200")
    private Integer totalSeats;

    @Min(value = 1, message = "Số cột ghế phải ít nhất 1")
    @Max(value = 8, message = "Số cột ghế tối đa 8")
    private Integer columns;

    @Min(value = 0, message = "Số hàng VIP không được âm")
    private Integer vipRows;

    @DecimalMin(value = "0.0", inclusive = true, message = "Phụ thu VIP không được âm")
    private BigDecimal vipExtraPrice;
}
