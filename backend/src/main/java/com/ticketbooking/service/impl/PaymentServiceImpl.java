package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.dto.request.SepayWebhookRequest;
import com.ticketbooking.dto.response.PaymentTransactionResponse;
import com.ticketbooking.dto.response.SepayConfigResponse;
import com.ticketbooking.dto.response.SepayWebhookResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.exception.UnauthorizedException;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentMethod;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentTransactionRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.PaymentService;
import com.ticketbooking.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final Pattern BOOKING_CODE_PATTERN = Pattern.compile("\\b(BK[A-Z0-9]{4,18})\\b", Pattern.CASE_INSENSITIVE);
    private static final int NOTE_MAX_LENGTH = 255;

    private final PaymentTransactionRepository paymentRepo;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TripSeatRepository tripSeatRepository;
    private final BookingExpirationHelper bookingExpirationHelper;
    private final TicketService ticketService;

    @Value("${app.sepay.api-key:}")
    private String sepayApiKey;
    @Value("${app.sepay.bank-code:MB}")
    private String sepayBankCode;
    @Value("${app.sepay.account-number:0000000000}")
    private String sepayAccountNumber;
    @Value("${app.sepay.account-name:TICKET BOOKING}")
    private String sepayAccountName;

    @Override
    @Transactional(noRollbackFor = ConflictException.class)
    public PaymentTransactionResponse processPayment(Long userId, boolean isAdmin, PaymentRequest request) {
        if (request == null || request.getBookingId() == null
                || !StringUtils.hasText(request.getIdempotencyKey())
                || request.getPaymentMethod() == null) {
            throw new BadRequestException("Thiếu bookingId, phương thức thanh toán hoặc Idempotency-Key");
        }

        String idempotencyKey = request.getIdempotencyKey().trim();
        if (idempotencyKey.length() > 64) {
            throw new BadRequestException("Idempotency-Key không được vượt quá 64 ký tự");
        }

        // Khóa Booking TRƯỚC bất kỳ non-locking SELECT nào để tránh MVCC snapshot cũ trong REPEATABLE READ
        Booking booking = bookingRepository.findByIdForUpdate(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn đặt vé"));

        boolean isOwner = booking.getUser().getId().equals(userId);
        if (!isOwner && (!isAdmin || request.getPaymentMethod() != PaymentMethod.MANUAL)) {
            throw new AccessDeniedException("Bạn không có quyền thanh toán đơn đặt vé này");
        }

        // Kiểm tra Idempotency-Key bằng locking read (FOR UPDATE) để luôn đọc bản ghi đã commit mới nhất
        Optional<PaymentTransaction> existing = paymentRepo.findByIdempotencyKeyForUpdate(idempotencyKey);
        if (existing.isPresent()) {
            PaymentTransaction tx = existing.get();
            if (!tx.getBooking().getId().equals(booking.getId())) {
                throw new ConflictException("Idempotency-Key đã được sử dụng cho một đơn đặt vé khác");
            }
            if (tx.getStatus() == PaymentStatus.PENDING) {
                throw new ConflictException("Giao dịch thanh toán đang được xử lý");
            }
            return toResponse(tx);
        }

        if (booking.getStatus() == BookingStatus.PAID || booking.getStatus() == BookingStatus.PROCESSING) {
            throw new ConflictException("Đơn đặt vé đã được thanh toán hoặc đang xử lý");
        }
        if (booking.getStatus() == BookingStatus.REFUND_NEEDED) {
            throw new ConflictException("Đơn đặt vé đang chờ hoàn tiền, không thể thanh toán");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.EXPIRED) {
            throw new ConflictException("Đơn đặt vé đã bị hủy hoặc hết hạn");
        }
        if (booking.getTrip().getStatus() != TripStatus.SCHEDULED) {
            throw new ConflictException("Chuyến đi đã khởi hành hoặc bị hủy, không thể thanh toán");
        }

        List<Ticket> activeTickets = ticketRepository.findByBookingIdWithTripSeat(booking.getId()).stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE && t.getTripSeat() != null)
                .toList();
        if (activeTickets.isEmpty()) {
            throw new ConflictException("Đơn đặt vé không còn vé hợp lệ để thanh toán");
        }

        List<Long> seatIdsToLock = activeTickets.stream()
                .map(t -> t.getTripSeat().getId())
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        List<TripSeat> lockedSeats = tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(seatIdsToLock);
        if (lockedSeats.size() != seatIdsToLock.size()) {
            throw new ResourceNotFoundException("Không tìm thấy thông tin ghế của đơn đặt vé");
        }

        LocalDateTime now = LocalDateTime.now();
        boolean bookingExpired = booking.getExpiresAt() != null && booking.getExpiresAt().isBefore(now);
        boolean anySeatExpired = lockedSeats.stream().anyMatch(ts ->
                ts.getStatus() == TripSeatStatus.HOLDING
                        && ts.getLockedUntil() != null
                        && ts.getLockedUntil().isBefore(now));

        if (bookingExpired || anySeatExpired) {
            bookingExpirationHelper.releaseTicketsAndSeats(booking, BookingStatus.EXPIRED);
            List<Long> expiredSeatIds = lockedSeats.stream().map(TripSeat::getId).toList();
            List<String> expiredSeatNums = lockedSeats.stream().map(ts -> ts.getSeat().getSeatNumber()).toList();
            throw new ConflictException(
                    "Đơn đặt vé đã hết hạn giữ ghế (10 phút). Ghế đã được giải phóng, vui lòng chọn lại ghế.",
                    expiredSeatIds,
                    expiredSeatNums
            );
        }

        List<Long> conflictSeatIds = new ArrayList<>();
        List<String> conflictSeatNums = new ArrayList<>();
        for (TripSeat ts : lockedSeats) {
            boolean heldByBookingOwner = ts.getStatus() == TripSeatStatus.HOLDING
                    && (ts.getLockedByUser() == null
                    || ts.getLockedByUser().getId().equals(booking.getUser().getId()));
            // Tương thích ngược với đơn PENDING cũ trước refactor (ghế đang BOOKED gắn với ACTIVE ticket của chính booking này)
            boolean legacyBookedForThisBooking = ts.getStatus() == TripSeatStatus.BOOKED;
            if (!heldByBookingOwner && !legacyBookedForThisBooking) {
                conflictSeatIds.add(ts.getId());
                conflictSeatNums.add(ts.getSeat().getSeatNumber());
            }
        }
        if (!conflictSeatIds.isEmpty()) {
            throw new ConflictException(
                    "Ghế " + String.join(", ", conflictSeatNums)
                            + " không còn hợp lệ để thanh toán. Vui lòng kiểm tra lại sơ đồ ghế.",
                    conflictSeatIds,
                    conflictSeatNums
            );
        }

        // Chuyển PROCESSING trước khi ghi giao dịch thanh toán PENDING -> SUCCESS
        booking.setStatus(BookingStatus.PROCESSING);
        bookingRepository.saveAndFlush(booking);

        String txRef = "TX" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        PaymentTransaction tx = PaymentTransaction.builder()
                .booking(booking)
                .idempotencyKey(idempotencyKey)
                .transactionRef(txRef)
                .amount(booking.getTotalAmount())
                .paymentMethod(request.getPaymentMethod())
                .status(PaymentStatus.PENDING)
                .build();
        paymentRepo.saveAndFlush(tx);

        tx.setStatus(PaymentStatus.SUCCESS);
        tx.setPaidAt(now);
        paymentRepo.save(tx);

        for (TripSeat ts : lockedSeats) {
            ts.setStatus(TripSeatStatus.BOOKED);
            ts.setLockedByUser(null);
            ts.setLockedUntil(null);
        }
        tripSeatRepository.saveAll(lockedSeats);

        booking.setStatus(BookingStatus.PAID);
        bookingRepository.save(booking);

        return toResponse(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentTransactionResponse getByIdempotencyKey(String key, Long userId, boolean isAdmin) {
        PaymentTransaction tx = paymentRepo.findByIdempotencyKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch"));
        if (!isAdmin && !tx.getBooking().getUser().getId().equals(userId)) {
            throw new AccessDeniedException("Bạn không có quyền xem giao dịch này");
        }
        return toResponse(tx);
    }

    @Override
    public SepayConfigResponse getSepayConfig() {
        return SepayConfigResponse.builder()
                .bankCode(sepayBankCode)
                .accountNumber(sepayAccountNumber)
                .accountName(sepayAccountName)
                .build();
    }

    /**
     * Webhook SePay. Luôn trả 200 cho giao dịch hợp lệ về mặt xác thực (kể cả khi bỏ qua/trùng lặp) để SePay không retry.
     * Thứ tự khóa chuẩn: Booking -> PaymentTransaction -> TripSeat.
     */
    @Override
    @Transactional
    public SepayWebhookResponse handleSepayWebhook(String authorizationHeader, SepayWebhookRequest payload) {
        verifySepayApiKey(authorizationHeader);
        if (payload == null) {
            throw new BadRequestException("Payload webhook SePay không hợp lệ");
        }
        if (StringUtils.hasText(payload.getTransferType()) && !"in".equalsIgnoreCase(payload.getTransferType().trim())) {
            return webhookResult(false, false, null, null, null, null, "Bỏ qua giao dịch tiền ra");
        }

        String sepayIdKey = payload.getId() != null ? "SEPAY-" + payload.getId() : null;
        String refCode = StringUtils.hasText(payload.getReferenceCode())
                ? truncate(payload.getReferenceCode().trim(), 100)
                : sepayIdKey;
        String idempotencyKey = sepayIdKey != null
                ? truncate(sepayIdKey, 64)
                : (refCode != null ? truncate("SEPAY-REF-" + refCode, 64) : null);
        if (idempotencyKey == null) {
            throw new BadRequestException("Thiếu mã giao dịch SePay (id hoặc referenceCode)");
        }

        String bookingCode = extractBookingCode(payload);
        if (bookingCode == null) {
            Optional<PaymentTransaction> dup = findExistingTransaction(idempotencyKey, refCode);
            if (dup.isPresent()) {
                return duplicateResult(dup.get());
            }
            log.warn("SePay webhook {} không chứa mã đơn đặt vé: {}", idempotencyKey, payload.getContent());
            return webhookResult(false, false, null, null, null, refCode,
                    "Không tìm thấy mã đơn đặt vé trong nội dung chuyển khoản");
        }

        // 1) Khóa Booking trước tiên
        Booking booking = bookingRepository.findByBookingCodeForUpdate(bookingCode).orElse(null);

        // 2) Idempotency: giao dịch SePay này đã xử lý rồi thì trả 200 ngay
        Optional<PaymentTransaction> existing = paymentRepo.findByIdempotencyKeyForUpdate(idempotencyKey);
        if (existing.isEmpty() && refCode != null) {
            existing = paymentRepo.findByTransactionRef(refCode);
        }
        if (existing.isPresent()) {
            return duplicateResult(existing.get());
        }
        if (booking == null) {
            log.warn("SePay webhook {}: không tìm thấy đơn {}", idempotencyKey, bookingCode);
            return webhookResult(false, false, bookingCode, null, null, refCode,
                    "Không tìm thấy đơn đặt vé " + bookingCode);
        }

        LocalDateTime now = LocalDateTime.now();
        BigDecimal transferAmount = payload.getTransferAmount() != null ? payload.getTransferAmount() : BigDecimal.ZERO;

        // 3) Đối soát số tiền
        if (transferAmount.compareTo(booking.getTotalAmount()) < 0) {
            PaymentTransaction failed = saveSepayTransaction(booking, idempotencyKey, refCode, transferAmount,
                    PaymentStatus.FAILED, null);
            booking.setNote(truncate("Chuyển khoản thiếu tiền: nhận " + transferAmount.stripTrailingZeros().toPlainString()
                    + ", cần " + booking.getTotalAmount().stripTrailingZeros().toPlainString(), NOTE_MAX_LENGTH));
            bookingRepository.save(booking);
            return webhookResult(false, false, booking.getBookingCode(), booking.getStatus(), failed.getStatus(),
                    refCode, "Số tiền chuyển khoản chưa đủ");
        }

        // 4) Đơn đã PAID / đã chờ hoàn tiền: ghi nhận khoản chuyển thêm, không đụng vào vé và ghế đã chốt
        if (booking.getStatus() == BookingStatus.PAID || booking.getStatus() == BookingStatus.REFUND_NEEDED) {
            PaymentTransaction extra = saveSepayTransaction(booking, idempotencyKey, refCode, transferAmount,
                    PaymentStatus.SUCCESS, now);
            booking.setNote(truncate("Nhận thêm giao dịch " + refCode + " cho đơn đã xử lý, cần kiểm tra hoàn tiền",
                    NOTE_MAX_LENGTH));
            bookingRepository.save(booking);
            return webhookResult(false, false, booking.getBookingCode(), booking.getStatus(), extra.getStatus(),
                    refCode, "Đơn đã được thanh toán trước đó");
        }

        // 5) Khóa ghế của các vé còn hiệu lực theo thứ tự ID tăng dần
        List<Ticket> activeTickets = ticketRepository.findByBookingIdWithTripSeat(booking.getId()).stream()
                .filter(t -> t.getStatus() == TicketStatus.ACTIVE && t.getTripSeat() != null)
                .toList();
        List<Long> seatIds = activeTickets.stream()
                .map(t -> t.getTripSeat().getId())
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        List<TripSeat> lockedSeats = seatIds.isEmpty()
                ? List.of()
                : tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(seatIds);

        Long ownerId = booking.getUser().getId();
        boolean bookingEligible = (booking.getStatus() == BookingStatus.PENDING
                || booking.getStatus() == BookingStatus.PROCESSING)
                && booking.getTrip().getStatus() == TripStatus.SCHEDULED
                && (booking.getExpiresAt() == null || !booking.getExpiresAt().isBefore(now));
        boolean allSeatsValidHolding = !lockedSeats.isEmpty()
                && lockedSeats.size() == seatIds.size()
                && lockedSeats.stream().allMatch(ts -> ts.getStatus() == TripSeatStatus.HOLDING
                && (ts.getLockedByUser() == null || ts.getLockedByUser().getId().equals(ownerId))
                && (ts.getLockedUntil() == null || !ts.getLockedUntil().isBefore(now)));

        if (bookingEligible && allSeatsValidHolding) {
            PaymentTransaction tx = saveSepayTransaction(booking, idempotencyKey, refCode, transferAmount,
                    PaymentStatus.SUCCESS, now);
            for (TripSeat ts : lockedSeats) {
                ts.setStatus(TripSeatStatus.BOOKED);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
            }
            tripSeatRepository.saveAll(lockedSeats);
            booking.setStatus(BookingStatus.PAID);
            booking.setNote(null);
            bookingRepository.save(booking);
            ticketService.issueTicketsForPaidBooking(booking, lockedSeats);
            return webhookResult(true, false, booking.getBookingCode(), BookingStatus.PAID, tx.getStatus(),
                    refCode, "Thanh toán thành công");
        }

        // 6) Quá hạn giữ ghế / đơn đã hủy / ghế đã bị người khác đặt: ghi nhận tiền, đánh dấu cần hoàn tiền.
        //    Tuyệt đối không ghi đè ghế đang BOOKED hoặc đang được người khác giữ.
        for (Ticket ticket : activeTickets) {
            ticket.setStatus(TicketStatus.CANCELLED);
        }
        if (!activeTickets.isEmpty()) {
            ticketRepository.saveAll(activeTickets);
        }
        List<TripSeat> ownHoldsToRelease = new ArrayList<>();
        for (TripSeat ts : lockedSeats) {
            if (ts.getStatus() == TripSeatStatus.HOLDING
                    && ts.getLockedByUser() != null
                    && ts.getLockedByUser().getId().equals(ownerId)) {
                ts.setStatus(TripSeatStatus.AVAILABLE);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
                ownHoldsToRelease.add(ts);
            }
        }
        if (!ownHoldsToRelease.isEmpty()) {
            tripSeatRepository.saveAll(ownHoldsToRelease);
        }
        PaymentTransaction lateTx = saveSepayTransaction(booking, idempotencyKey, refCode, transferAmount,
                PaymentStatus.SUCCESS, now);
        booking.setStatus(BookingStatus.REFUND_NEEDED);
        booking.setNote(truncate("Khách chuyển khoản sau khi hết thời gian giữ ghế (10 phút) hoặc ghế đã có người "
                + "khác đặt - cần hoàn tiền", NOTE_MAX_LENGTH));
        bookingRepository.save(booking);
        return webhookResult(true, false, booking.getBookingCode(), BookingStatus.REFUND_NEEDED, lateTx.getStatus(),
                refCode, "Đã ghi nhận tiền nhưng ghế không còn giữ, đơn cần hoàn tiền");
    }

    private void verifySepayApiKey(String authorizationHeader) {
        boolean valid = false;
        if (StringUtils.hasText(sepayApiKey) && StringUtils.hasText(authorizationHeader)
                && authorizationHeader.length() > 7
                && authorizationHeader.regionMatches(true, 0, "Apikey ", 0, 7)) {
            byte[] expected = sepayApiKey.getBytes(StandardCharsets.UTF_8);
            byte[] actual = authorizationHeader.substring(7).trim().getBytes(StandardCharsets.UTF_8);
            valid = MessageDigest.isEqual(expected, actual);
        }
        if (!valid) {
            throw new UnauthorizedException("API key SePay không hợp lệ hoặc bị thiếu");
        }
    }

    private String extractBookingCode(SepayWebhookRequest payload) {
        for (String source : new String[]{payload.getCode(), payload.getContent(), payload.getDescription()}) {
            if (!StringUtils.hasText(source)) {
                continue;
            }
            Matcher matcher = BOOKING_CODE_PATTERN.matcher(source);
            if (matcher.find()) {
                return matcher.group(1).toUpperCase();
            }
        }
        return null;
    }

    private Optional<PaymentTransaction> findExistingTransaction(String idempotencyKey, String refCode) {
        Optional<PaymentTransaction> existing = paymentRepo.findByIdempotencyKey(idempotencyKey);
        if (existing.isEmpty() && refCode != null) {
            existing = paymentRepo.findByTransactionRef(refCode);
        }
        return existing;
    }

    private PaymentTransaction saveSepayTransaction(Booking booking, String idempotencyKey, String refCode,
                                                    BigDecimal amount, PaymentStatus status, LocalDateTime paidAt) {
        PaymentTransaction tx = PaymentTransaction.builder()
                .booking(booking)
                .idempotencyKey(idempotencyKey)
                .transactionRef(refCode)
                .amount(amount)
                .paymentMethod(PaymentMethod.SEPAY)
                .status(status)
                .paidAt(paidAt)
                .build();
        return paymentRepo.saveAndFlush(tx);
    }

    private SepayWebhookResponse duplicateResult(PaymentTransaction tx) {
        Booking b = tx.getBooking();
        return SepayWebhookResponse.builder()
                .success(true)
                .duplicate(true)
                .processed(false)
                .bookingCode(b.getBookingCode())
                .bookingStatus(b.getStatus())
                .paymentStatus(tx.getStatus())
                .transactionRef(tx.getTransactionRef())
                .message("Giao dịch đã được xử lý trước đó")
                .build();
    }

    private SepayWebhookResponse webhookResult(boolean processed, boolean duplicate, String bookingCode,
                                               BookingStatus bookingStatus, PaymentStatus paymentStatus,
                                               String transactionRef, String message) {
        return SepayWebhookResponse.builder()
                .success(true)
                .duplicate(duplicate)
                .processed(processed)
                .bookingCode(bookingCode)
                .bookingStatus(bookingStatus)
                .paymentStatus(paymentStatus)
                .transactionRef(transactionRef)
                .message(message)
                .build();
    }

    private static String truncate(String value, int max) {
        return value != null && value.length() > max ? value.substring(0, max) : value;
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
