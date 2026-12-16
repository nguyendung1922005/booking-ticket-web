package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.response.SeatMapResponse;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.exception.UnauthorizedException;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.User;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.repository.UserRepository;
import com.ticketbooking.service.TripSeatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TripSeatServiceImpl implements TripSeatService {

    private static final int HOLD_DURATION_MINUTES = 10;
    /** Số ghế tối đa một tài khoản được giữ cùng lúc trên một chuyến (chống giữ chỗ hàng loạt). */
    static final int MAX_SEATS_PER_BOOKING = 8;
    private static final int EXPIRED_HOLD_SCAN_LIMIT = 1000;
    private static final int EXPIRED_HOLD_BATCH_SIZE = 50;

    private final TripSeatRepository tripSeatRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final BookingExpirationHelper bookingExpirationHelper;
    private final TransactionTemplate transactionTemplate;
    private final LockRetryExecutor lockRetryExecutor;

    @Override
    @Transactional(readOnly = true)
    public List<TripSeatResponse> getSeatsByTrip(Long tripId) {
        return getSeatsByTrip(tripId, null, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TripSeatResponse> getSeatsByTrip(Long tripId, String currentUserEmail, boolean isAdmin) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResourceNotFoundException("Không tìm thấy chuyến đi");
        }
        LocalDateTime now = LocalDateTime.now();
        return tripSeatRepository.findByTripId(tripId)
                .stream()
                .sorted(Comparator
                        .comparingInt((TripSeat ts) -> ts.getSeat().getRowIndex())
                        .thenComparingInt(ts -> ts.getSeat().getColIndex()))
                .map(ts -> toResponse(ts, now, currentUserEmail, isAdmin))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SeatMapResponse getSeatMap(Long tripId, String currentUserEmail, boolean isAdmin) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));

        LocalDateTime now = LocalDateTime.now();
        List<TripSeat> tripSeats = tripSeatRepository.findByTripId(tripId)
                .stream()
                .sorted(Comparator
                        .comparingInt((TripSeat ts) -> ts.getSeat().getRowIndex())
                        .thenComparingInt(ts -> ts.getSeat().getColIndex()))
                .toList();

        List<TripSeatResponse> seatResponses = tripSeats.stream()
                .map(ts -> toResponse(ts, now, currentUserEmail, isAdmin))
                .collect(Collectors.toList());

        int maxRow = seatResponses.stream()
                .map(TripSeatResponse::getRowIndex)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0);
        int maxCol = seatResponses.stream()
                .map(TripSeatResponse::getColIndex)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0);

        int rowCount = seatResponses.isEmpty() ? 0 : maxRow + 1;
        int colCount = seatResponses.isEmpty() ? 0 : maxCol + 1;
        int aisleAfterCol = resolveAisleAfterCol(colCount);

        long availableCount = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE)
                .count();
        long holdingCount = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.HOLDING)
                .count();
        long bookedCount = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.BOOKED)
                .count();
        long myHeldCount = seatResponses.stream()
                .filter(TripSeatResponse::isHeldByCurrentUser)
                .count();

        long availableStd = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE && s.getSeatType() == SeatType.STANDARD)
                .count();
        long availableVip = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE && s.getSeatType() == SeatType.VIP)
                .count();

        BigDecimal minAvailPrice = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE)
                .map(TripSeatResponse::getFinalPrice)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(trip.getBasePrice());
        BigDecimal maxAvailPrice = seatResponses.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE)
                .map(TripSeatResponse::getFinalPrice)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(trip.getBasePrice());

        LocalDateTime myHoldExpiresAt = seatResponses.stream()
                .filter(TripSeatResponse::isHeldByCurrentUser)
                .map(TripSeatResponse::getLockedUntil)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);

        Long pendingBookingId = null;
        String pendingBookingCode = null;
        if (currentUserEmail != null) {
            User currentUser = userRepository.findByEmail(currentUserEmail).orElse(null);
            if (currentUser != null) {
                var pendingBookings = bookingRepository.findActivePendingBookingsByUserAndTrip(
                        currentUser.getId(), tripId, now);
                if (!pendingBookings.isEmpty()) {
                    pendingBookingId = pendingBookings.get(0).getId();
                    pendingBookingCode = pendingBookings.get(0).getBookingCode();
                }
            }
        }

        TripResponse tripDto = TripResponse.builder()
                .id(trip.getId())
                .origin(trip.getRoute().getOrigin())
                .destination(trip.getRoute().getDestination())
                .durationMinutes(trip.getRoute().getDurationMinutes())
                .departureTime(trip.getDepartureTime())
                .arrivalTime(trip.getArrivalTime())
                .basePrice(trip.getBasePrice())
                .status(trip.getStatus())
                .vehicleType(trip.getVehicle().getType())
                .vehicleName(trip.getVehicle().getName())
                .vehicleCode(trip.getVehicle().getCode())
                .vehicleId(trip.getVehicle().getId())
                .routeId(trip.getRoute().getId())
                .availableSeats((int) availableCount)
                .availableStandardSeats((int) availableStd)
                .availableVipSeats((int) availableVip)
                .minSeatPrice(minAvailPrice)
                .maxSeatPrice(maxAvailPrice)
                .totalSeats(trip.getVehicle().getTotalSeats())
                .build();

        return SeatMapResponse.builder()
                .trip(tripDto)
                .rowCount(rowCount)
                .colCount(colCount)
                .aisleAfterCol(aisleAfterCol)
                .maxSeatsPerBooking(MAX_SEATS_PER_BOOKING)
                .availableCount(availableCount)
                .holdingCount(holdingCount)
                .bookedCount(bookedCount)
                .myHeldCount(myHeldCount)
                .myHoldExpiresAt(myHoldExpiresAt)
                .pendingBookingId(pendingBookingId)
                .pendingBookingCode(pendingBookingCode)
                .serverTime(now)
                .seats(seatResponses)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TripSeatResponse> suggestSeats(Long tripId, int count, SeatType seatType, String currentUserEmail) {
        if (count < 1 || count > MAX_SEATS_PER_BOOKING) {
            throw new BadRequestException("Số ghế cần gợi ý phải từ 1 đến " + MAX_SEATS_PER_BOOKING);
        }
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));
        if (trip.getStatus() != TripStatus.SCHEDULED) {
            throw new ConflictException("Chuyến đi đã khởi hành hoặc đã bị hủy, không thể gợi ý ghế");
        }

        LocalDateTime now = LocalDateTime.now();
        List<TripSeatResponse> seatResponses = tripSeatRepository.findByTripId(tripId).stream()
                .map(ts -> toResponse(ts, now, currentUserEmail, false))
                .toList();
        int colCount = seatResponses.stream()
                .map(TripSeatResponse::getColIndex)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .map(c -> c + 1)
                .orElse(0);

        List<TripSeatResponse> suggestion = SeatSuggestionEngine.suggest(
                seatResponses, count, seatType, resolveAisleAfterCol(colCount));
        if (suggestion.isEmpty()) {
            String tier = seatType == SeatType.VIP ? "hạng VIP " : seatType == SeatType.STANDARD ? "hạng phổ thông " : "";
            throw new BadRequestException("Chuyến đi không còn đủ " + count + " ghế " + tier + "trống để gợi ý");
        }
        return suggestion;
    }

    @Override
    public List<TripSeatResponse> holdSeats(Long userId, HoldSeatsRequest request) {
        if (request == null) {
            throw new BadRequestException("Yêu cầu giữ ghế không hợp lệ");
        }

        boolean hasTripSeatIds = request.getTripSeatIds() != null && !request.getTripSeatIds().isEmpty();
        boolean hasTripAndSeatIds = request.getTripId() != null
                && request.getSeatIds() != null
                && !request.getSeatIds().isEmpty();

        List<Long> targetTripSeatIds;
        if (hasTripSeatIds) {
            targetTripSeatIds = request.getTripSeatIds().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted()
                    .toList();
            if (targetTripSeatIds.isEmpty()) {
                throw new BadRequestException("Vui lòng chọn ít nhất một ghế");
            }
        } else if (hasTripAndSeatIds) {
            if (!tripRepository.existsById(request.getTripId())) {
                throw new ResourceNotFoundException("Không tìm thấy chuyến đi");
            }
            List<Long> sortedSeatIds = request.getSeatIds().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted()
                    .toList();
            if (sortedSeatIds.isEmpty()) {
                throw new BadRequestException("Vui lòng chọn ít nhất một ghế");
            }
            targetTripSeatIds = tripSeatRepository.findIdsByTripAndSeatIds(request.getTripId(), sortedSeatIds);
            if (targetTripSeatIds.size() != sortedSeatIds.size()) {
                throw new ResourceNotFoundException("Một hoặc nhiều ghế không tồn tại trên chuyến đi này");
            }
        } else {
            throw new BadRequestException("Vui lòng chọn ít nhất một ghế");
        }

        if (targetTripSeatIds.size() > MAX_SEATS_PER_BOOKING) {
            throw new BadRequestException("Mỗi lần chỉ được giữ tối đa " + MAX_SEATS_PER_BOOKING + " ghế");
        }

        // Hết hạn các đơn PENDING quá hạn TRƯỚC khi mở transaction khóa TripSeat (đảm bảo thứ tự khóa Booking -> TripSeat)
        bookingExpirationHelper.expireStaleBookingsForTripSeats(targetTripSeatIds);

        return lockRetryExecutor.execute("holdSeats", () -> transactionTemplate.execute(status -> {
            // 1) Khóa User TRƯỚC TIÊN: tuần tự hóa các request giữ ghế song song của cùng tài khoản để bước đếm
            //    giới hạn ghế bên dưới không bị race. Đây cũng là câu lệnh đầu tiên của transaction, nên với
            //    MySQL REPEATABLE READ snapshot của các SELECT thường phía sau chỉ được tạo SAU khi đã có khóa.
            User user = userRepository.findByIdForUpdate(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
            if (!Boolean.TRUE.equals(user.getIsActive())) {
                throw new UnauthorizedException("Tài khoản của bạn đã bị khóa");
            }

            // 2) Khóa ghế theo thứ tự ID tăng dần (thứ tự khóa chuẩn Booking -> User -> TripSeat)
            List<TripSeat> lockedSeats = tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(targetTripSeatIds);
            if (lockedSeats.size() != targetTripSeatIds.size()) {
                throw new ResourceNotFoundException("Một hoặc nhiều ghế không tồn tại");
            }

            Trip trip = lockedSeats.get(0).getTrip();
            Long resolvedTripId = trip.getId();
            if (request.getTripId() != null && !request.getTripId().equals(resolvedTripId)) {
                throw new BadRequestException("Ghế được chọn không thuộc chuyến đi đã yêu cầu");
            }
            boolean sameTrip = lockedSeats.stream()
                    .allMatch(ts -> ts.getTrip().getId().equals(resolvedTripId));
            if (!sameTrip) {
                throw new BadRequestException("Tất cả ghế giữ phải thuộc cùng một chuyến đi");
            }
            if (trip.getStatus() != TripStatus.SCHEDULED) {
                throw new ConflictException("Chuyến đi đã khởi hành hoặc đã bị hủy, không thể giữ ghế");
            }

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime holdUntil = now.plusMinutes(HOLD_DURATION_MINUTES);

            long otherActiveHolds = tripSeatRepository.countActiveHoldsByUserOnTripExcluding(
                    resolvedTripId, userId, now, targetTripSeatIds);
            if (otherActiveHolds + lockedSeats.size() > MAX_SEATS_PER_BOOKING) {
                throw new BadRequestException("Bạn đang giữ " + otherActiveHolds + " ghế khác trên chuyến này. "
                        + "Mỗi tài khoản chỉ được giữ tối đa " + MAX_SEATS_PER_BOOKING
                        + " ghế, vui lòng hủy bớt ghế đang giữ.");
            }

            Map<Long, Ticket> activeTicketBySeatId = ticketRepository.findActiveByTripSeatIdsWithDetails(targetTripSeatIds)
                    .stream()
                    .collect(Collectors.toMap(t -> t.getTripSeat().getId(), t -> t, (a, b) -> a));

            List<Long> conflictingIds = new ArrayList<>();
            List<String> conflictingNumbers = new ArrayList<>();
            List<String> ownPendingCodes = new ArrayList<>();

            for (TripSeat ts : lockedSeats) {
                Ticket activeTicket = activeTicketBySeatId.get(ts.getId());
                if (activeTicket != null) {
                    conflictingIds.add(ts.getId());
                    conflictingNumbers.add(ts.getSeat().getSeatNumber());
                    if (activeTicket.getBooking().getUser().getId().equals(userId)
                            && activeTicket.getBooking().getStatus() == BookingStatus.PENDING) {
                        ownPendingCodes.add(activeTicket.getBooking().getBookingCode());
                    }
                    continue;
                }

                boolean isAvailable = ts.getStatus() == TripSeatStatus.AVAILABLE;
                boolean isExpiredHold = ts.getStatus() == TripSeatStatus.HOLDING
                        && ts.getLockedUntil() != null
                        && ts.getLockedUntil().isBefore(now);
                boolean isOwnActiveHold = ts.getStatus() == TripSeatStatus.HOLDING
                        && ts.getLockedByUser() != null
                        && ts.getLockedByUser().getId().equals(userId)
                        && (ts.getLockedUntil() == null || !ts.getLockedUntil().isBefore(now));

                if (!isAvailable && !isExpiredHold && !isOwnActiveHold) {
                    conflictingIds.add(ts.getId());
                    conflictingNumbers.add(ts.getSeat().getSeatNumber());
                }
            }

            if (!conflictingIds.isEmpty()) {
                String message = (!ownPendingCodes.isEmpty() && ownPendingCodes.size() == conflictingIds.size())
                        ? "Ghế " + String.join(", ", conflictingNumbers)
                                + " đang thuộc đơn chờ thanh toán " + ownPendingCodes.stream().distinct().collect(Collectors.joining(", "))
                                + ". Vui lòng thanh toán tiếp hoặc hủy đơn trước khi chọn lại."
                        : "Ghế " + String.join(", ", conflictingNumbers)
                                + " vừa được hành khách khác giữ hoặc đã đặt. Vui lòng làm mới sơ đồ ghế và chọn lại.";
                throw new ConflictException(message, conflictingIds, conflictingNumbers);
            }

            for (TripSeat ts : lockedSeats) {
                ts.setStatus(TripSeatStatus.HOLDING);
                ts.setLockedByUser(user);
                ts.setLockedUntil(holdUntil);
                BigDecimal extra = ts.getSeat().getExtraPrice() != null
                        ? ts.getSeat().getExtraPrice()
                        : BigDecimal.ZERO;
                ts.setFinalPrice(trip.getBasePrice().add(extra));
            }

            List<TripSeat> saved = tripSeatRepository.saveAll(lockedSeats);
            return saved.stream()
                    .sorted(Comparator
                            .comparingInt((TripSeat ts) -> ts.getSeat().getRowIndex())
                            .thenComparingInt(ts -> ts.getSeat().getColIndex()))
                    .map(ts -> toResponse(ts, now, user.getEmail(), false))
                    .collect(Collectors.toList());
        }));
    }

    @Override
    @Transactional
    public void releaseSeats(Long userId, List<Long> tripSeatIds) {
        if (tripSeatIds == null || tripSeatIds.isEmpty()) {
            return;
        }
        List<Long> sortedIds = tripSeatIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (sortedIds.isEmpty()) {
            return;
        }

        // Tuân thủ thứ tự khóa Booking -> TripSeat nếu ghế đang gắn với đơn chờ thanh toán của chính userId
        List<Long> activeBookingIds = ticketRepository.findActiveBookingIdsByTripSeatIds(sortedIds);
        for (Long bookingId : activeBookingIds) {
            var booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
            if (booking == null || !booking.getUser().getId().equals(userId)) {
                continue;
            }
            if (booking.getStatus() == BookingStatus.PENDING) {
                bookingExpirationHelper.releaseTicketsAndSeats(booking, BookingStatus.CANCELLED);
            } else if (booking.getStatus() == BookingStatus.PROCESSING || booking.getStatus() == BookingStatus.PAID) {
                throw new ConflictException("Ghế đang thuộc đơn đặt vé đang xử lý hoặc đã thanh toán, không thể hủy giữ");
            }
        }

        List<TripSeat> seats = tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(sortedIds);
        List<TripSeat> toRelease = new ArrayList<>();
        for (TripSeat ts : seats) {
            if (ts.getStatus() == TripSeatStatus.HOLDING
                    && ts.getLockedByUser() != null
                    && ts.getLockedByUser().getId().equals(userId)) {
                ts.setStatus(TripSeatStatus.AVAILABLE);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
                toRelease.add(ts);
            }
        }
        if (!toRelease.isEmpty()) {
            tripSeatRepository.saveAll(toRelease);
        }
    }

    @Override
    @Transactional
    public void releaseMyHoldsByTrip(Long userId, Long tripId) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResourceNotFoundException("Không tìm thấy chuyến đi");
        }
        LocalDateTime now = LocalDateTime.now();
        var pendingBookings = bookingRepository.findActivePendingBookingsByUserAndTrip(userId, tripId, now);
        for (var pending : pendingBookings) {
            var lockedBooking = bookingRepository.findByIdForUpdate(pending.getId()).orElse(null);
            if (lockedBooking != null && lockedBooking.getStatus() == BookingStatus.PENDING) {
                bookingExpirationHelper.releaseTicketsAndSeats(lockedBooking, BookingStatus.CANCELLED);
            }
        }

        List<TripSeat> myHeldSeats = tripSeatRepository.findByTripIdAndLockedByUserIdAndStatusForUpdate(
                tripId, userId, TripSeatStatus.HOLDING);
        if (myHeldSeats.isEmpty()) {
            return;
        }
        for (TripSeat ts : myHeldSeats) {
            ts.setStatus(TripSeatStatus.AVAILABLE);
            ts.setLockedByUser(null);
            ts.setLockedUntil(null);
        }
        tripSeatRepository.saveAll(myHeldSeats);
    }

    @Override
    @Scheduled(
            fixedDelayString = "${app.seat-hold.cleanup-interval-ms:30000}",
            initialDelayString = "${app.seat-hold.cleanup-initial-delay-ms:30000}")
    public void releaseExpiredHolds() {
        LocalDateTime now = LocalDateTime.now();
        int expiredBookingCount = 0;
        int releasedSeatCount = 0;
        List<Long> expiredBookingIds = bookingRepository.findExpiredPendingBookingIds(now);
        for (Long bookingId : expiredBookingIds) {
            try {
                if (bookingExpirationHelper.expireBookingIfExpired(bookingId)) {
                    expiredBookingCount++;
                }
            } catch (PessimisticLockingFailureException ex) {
                // Đơn đang bị request khác khóa (vd. đang thanh toán) -> để lượt chạy sau xử lý, không chặn các đơn còn lại
                log.debug("Bỏ qua đơn {} đang bị khóa, sẽ thử lại ở lượt sau", bookingId);
            }
        }

        List<Long> expiredSeatIds = tripSeatRepository.findExpiredHoldIds(
                LocalDateTime.now(), PageRequest.of(0, EXPIRED_HOLD_SCAN_LIMIT));
        for (int from = 0; from < expiredSeatIds.size(); from += EXPIRED_HOLD_BATCH_SIZE) {
            List<Long> batch = expiredSeatIds.subList(from, Math.min(from + EXPIRED_HOLD_BATCH_SIZE, expiredSeatIds.size()));
            try {
                Integer released = transactionTemplate.execute(status -> releaseExpiredHoldBatch(batch));
                releasedSeatCount += released != null ? released : 0;
            } catch (PessimisticLockingFailureException ex) {
                log.debug("Bỏ qua lô ghế hết hạn đang bị khóa, sẽ thử lại ở lượt sau: {}", batch);
            }
        }
        if (expiredBookingCount > 0 || releasedSeatCount > 0) {
            log.info("Đã tự động giải phóng {} đơn PENDING quá hạn và {} ghế HOLDING hết hạn",
                    expiredBookingCount, releasedSeatCount);
        }
    }

    /**
     * Khóa lô ghế theo thứ tự ID tăng dần (cùng thứ tự với giữ ghế / đặt vé / thanh toán) rồi kiểm tra lại điều kiện
     * trên dữ liệu đã khóa. Ghế còn vé ACTIVE thuộc đơn nào đó thì để BookingExpirationHelper xử lý theo đơn.
     */
    private int releaseExpiredHoldBatch(List<Long> batch) {
        List<TripSeat> seats = tripSeatRepository.findAllByIdsWithLockOrderByIdAsc(batch);
        Set<Long> seatsWithActiveTicket = new HashSet<>(ticketRepository.findTripSeatIdsWithActiveTicket(batch));
        LocalDateTime now = LocalDateTime.now();
        List<TripSeat> toRelease = new ArrayList<>();
        for (TripSeat ts : seats) {
            boolean stillExpiredHold = ts.getStatus() == TripSeatStatus.HOLDING
                    && ts.getLockedUntil() != null
                    && ts.getLockedUntil().isBefore(now);
            if (stillExpiredHold && !seatsWithActiveTicket.contains(ts.getId())) {
                ts.setStatus(TripSeatStatus.AVAILABLE);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
                toRelease.add(ts);
            }
        }
        if (!toRelease.isEmpty()) {
            tripSeatRepository.saveAll(toRelease);
        }
        return toRelease.size();
    }

    private int resolveAisleAfterCol(int colCount) {
        if (colCount <= 1) return -1;
        if (colCount == 2) return 0;
        if (colCount == 3) return 1;
        return (colCount / 2) - 1;
    }

    private TripSeatResponse toResponse(TripSeat ts, LocalDateTime now, String currentUserEmail, boolean isAdmin) {
        boolean isExpiredHold = ts.getStatus() == TripSeatStatus.HOLDING
                && ts.getLockedUntil() != null
                && ts.getLockedUntil().isBefore(now);
        TripSeatStatus effectiveStatus = isExpiredHold ? TripSeatStatus.AVAILABLE : ts.getStatus();

        boolean isActiveHold = effectiveStatus == TripSeatStatus.HOLDING;
        boolean heldByCurrentUser = isActiveHold
                && currentUserEmail != null
                && ts.getLockedByUser() != null
                && currentUserEmail.equalsIgnoreCase(ts.getLockedByUser().getEmail());

        LocalDateTime effectiveLockedUntil = isActiveHold ? ts.getLockedUntil() : null;
        Long remainingSeconds = null;
        if (isActiveHold && effectiveLockedUntil != null) {
            long seconds = Duration.between(now, effectiveLockedUntil).getSeconds();
            remainingSeconds = Math.max(0L, seconds);
        }

        String visibleLockedEmail = (isActiveHold && ts.getLockedByUser() != null && (isAdmin || heldByCurrentUser))
                ? ts.getLockedByUser().getEmail()
                : null;

        return TripSeatResponse.builder()
                .id(ts.getId())
                .seatId(ts.getSeat().getId())
                .seatNumber(ts.getSeat().getSeatNumber())
                .seatType(ts.getSeat().getSeatType())
                .rowIndex(ts.getSeat().getRowIndex())
                .colIndex(ts.getSeat().getColIndex())
                .extraPrice(ts.getSeat().getExtraPrice())
                .finalPrice(ts.getFinalPrice())
                .status(effectiveStatus)
                .lockedUntil(effectiveLockedUntil)
                .remainingHoldSeconds(remainingSeconds)
                .heldByCurrentUser(heldByCurrentUser)
                .lockedByUserEmail(visibleLockedEmail)
                .build();
    }
}
