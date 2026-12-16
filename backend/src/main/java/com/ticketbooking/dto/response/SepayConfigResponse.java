package com.ticketbooking.dto.response;

import lombok.*;

/** Thông tin tài khoản nhận tiền để dựng QR. Tuyệt đối không chứa API key. */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class SepayConfigResponse {
    private String bankCode;
    private String accountNumber;
    private String accountName;
}
