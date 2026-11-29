package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.response.PaymentTransactionResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentTransactionRepository;
import com.ticketbooking.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentTransactionRepository paymentRepo;
    private final BookingRepository bookingRepository;

    @Override
    @Transactional
    public PaymentTransactionResponse processPayment(PaymentRequest request) {
        // Idempotency: nếu đã xử lý với key này rồi thì trả về kết quả cũ
        Optional<PaymentTransaction> existing = paymentRepo.findByIdempotencyKey(request.getIdempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));

        if (booking.getStatus() == BookingStatus.PAID) {
            throw new BadRequestException("Đơn đặt vé đã được thanh toán");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.EXPIRED) {
            throw new BadRequestException("Đơn đặt vé đã bị hủy hoặc hết hạn");
        }

        // Giả lập xử lý thanh toán thành công
        LocalDateTime now = LocalDateTime.now();
        String txRef = "TX" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        PaymentTransaction tx = PaymentTransaction.builder()
                .booking(booking)
                .idempotencyKey(request.getIdempotencyKey())
                .transactionRef(txRef)
                .amount(booking.getTotalAmount())
                .paymentMethod(request.getPaymentMethod())
                .status(PaymentStatus.SUCCESS)
                .paidAt(now)
                .build();
        paymentRepo.save(tx);

        // Cập nhật trạng thái booking
        booking.setStatus(BookingStatus.PAID);
        bookingRepository.save(booking);

        return toResponse(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentTransactionResponse getByIdempotencyKey(String key) {
        return toResponse(paymentRepo.findByIdempotencyKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch")));
    }

    private PaymentTransactionResponse toResponse(PaymentTransaction tx) {
        return PaymentTransactionResponse.builder()
                .id(tx.getId())
                .bookingId(tx.getBooking().getId())
                .bookingCode(tx.getBooking().getBookingCode())
                .idempotencyKey(tx.getIdempotencyKey())
                .transactionRef(tx.getTransactionRef())
                .amount(tx.getAmount())
                .paymentMethod(tx.getPaymentMethod())
                .status(tx.getStatus())
                .paidAt(tx.getPaidAt())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
