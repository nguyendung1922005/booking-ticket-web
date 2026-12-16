package com.ticketbooking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.model.Booking;
import com.ticketbooking.model.PaymentTransaction;
import com.ticketbooking.model.Ticket;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.BookingStatus;
import com.ticketbooking.model.enums.PaymentMethod;
import com.ticketbooking.model.enums.PaymentStatus;
import com.ticketbooking.model.enums.TicketStatus;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.PaymentTransactionRepository;
import com.ticketbooking.repository.TicketRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.security.JwtTokenProvider;
import com.ticketbooking.service.TripSeatService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${booking.test.datasource.url:jdbc:h2:mem:booking_concurrency_test;DB_CLOSE_DELAY=-1}",
        "spring.datasource.driver-class-name=${booking.test.datasource.driver:org.h2.Driver}",
        "spring.datasource.username=${booking.test.datasource.username:sa}",
        "spring.datasource.password=${booking.test.datasource.password:}",
        "spring.jpa.properties.hibernate.dialect=${booking.test.hibernate.dialect:org.hibernate.dialect.H2Dialect}",
        "spring.jpa.hibernate.ddl-auto=${booking.test.ddl-auto:create-drop}",
        "spring.jpa.show-sql=false",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.mode=${booking.test.sql-init:always}",
        "spring.sql.init.continue-on-error=false",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.data-locations=classpath:seat-map-fixtures.sql",
        "logging.level.org.hibernate.SQL=OFF"
})
@AutoConfigureMockMvc
class BookingConcurrencyIntegrationTest {

    private static final long TRIP_ID = 8L;
    /** Chuyến máy bay 24 ghế: đủ ghế để thử vượt giới hạn giữ ghế mỗi tài khoản. */
    private static final long FLIGHT_TRIP_ID = 7L;
    private static final String USER_A = "user@ticketbooking.vn";
    private static final String USER_B = "linh.tran@ticketbooking.vn";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private TripSeatService tripSeatService;

    private final List<Long> createdBookingIds = new ArrayList<>();
    private final Set<Long> tripSeatIdsToReset = new HashSet<>();

    @AfterEach
    void cleanUpTestState() {
        for (Long bookingId : createdBookingIds) {
            List<PaymentTransaction> txs = paymentTransactionRepository.findByBookingId(bookingId);
            if (!txs.isEmpty()) {
                paymentTransactionRepository.deleteAll(txs);
            }
            List<Ticket> tickets = ticketRepository.findByBookingId(bookingId);
            if (!tickets.isEmpty()) {
                ticketRepository.deleteAll(tickets);
            }
            bookingRepository.findById(bookingId).ifPresent(bookingRepository::delete);
        }
        createdBookingIds.clear();

        if (!tripSeatIdsToReset.isEmpty()) {
            List<TripSeat> seats = tripSeatRepository.findAllByIds(new ArrayList<>(tripSeatIdsToReset));
            for (TripSeat ts : seats) {
                ts.setStatus(TripSeatStatus.AVAILABLE);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
                BigDecimal extra = ts.getSeat().getExtraPrice() != null ? ts.getSeat().getExtraPrice() : BigDecimal.ZERO;
                ts.setFinalPrice(ts.getTrip().getBasePrice().add(extra));
            }
            tripSeatRepository.saveAll(seats);
            tripSeatIdsToReset.clear();
        }
    }

    @Test
    void concurrentSingleSeatHoldAllowsOnlyOneOwner() throws Exception {
        Long seat = availableSeatIds(1).get(0);
        assertOnlyOneHoldSucceeds(List.of(seat), List.of(seat), List.of(seat));
    }

    @Test
    void concurrentReversedMultiSeatHoldReturnsBusinessConflict() throws Exception {
        List<Long> seats = availableSeatIds(2);
        assertOnlyOneHoldSucceeds(seats, List.of(seats.get(1), seats.get(0)), seats);
    }

    @Test
    void concurrentPartiallyOverlappingHoldLeavesLosersExclusiveSeatAvailable() throws Exception {
        List<Long> seats = availableSeatIds(3);
        Long sharedSeat = seats.get(1);
        assertOnlyOneHoldSucceeds(seats.subList(0, 2), seats.subList(1, 3), List.of(sharedSeat));
    }

    @Test
    void createBookingKeepsSeatHoldingUntilPaymentAndConcurrentCreateConflicts() throws Exception {
        Long seat = availableSeatIds(1).get(0);
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, TRIP_ID, seat);

        BookingRequest request = buildBookingRequest(TRIP_ID, seat, "Nguyen Van A");
        String payload = objectMapper.writeValueAsString(request);
        long bookingsBefore = bookingRepository.count();
        Callable<MvcResult> create = () -> mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andReturn();

        List<MvcResult> results = runConcurrently(List.of(create, create));
        for (MvcResult result : results) {
            if (result.getResponse().getStatus() == 200) {
                createdBookingIds.add(resultData(result).get("id").asLong());
            }
        }
        assertThat(statuses(results)).containsExactlyInAnyOrder(200, 409);

        Long bookingId = createdBookingIds.get(0);
        assertThat(bookingRepository.count()).isEqualTo(bookingsBefore + 1);
        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(tripSeatRepository.findById(seat).orElseThrow().getStatus()).isEqualTo(TripSeatStatus.HOLDING);
        assertThat(ticketRepository.findActiveByTripSeatIdsWithDetails(List.of(seat)))
                .singleElement().satisfies(ticket -> assertThat(ticket.getBooking().getId()).isEqualTo(bookingId));
    }

    @Test
    void concurrentIdempotentPaymentChargesOnceAndRejectsDifferentKeyAfterPaid() throws Exception {
        Long seat = availableSeatIds(1).get(0);
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, TRIP_ID, seat);
        Long bookingId = createBooking(token, TRIP_ID, seat, "Tran Thi B");

        String key = UUID.randomUUID().toString();
        Callable<MvcResult> pay = () -> payForBooking(token, bookingId, key);
        List<MvcResult> results = runConcurrently(List.of(pay, pay, pay, pay));
        assertThat(statuses(results)).containsExactly(200, 200, 200, 200);

        PaymentTransaction transaction = assertPaidOnce(bookingId, seat, key);
        for (MvcResult result : results) {
            JsonNode data = resultData(result);
            assertThat(data.get("id").asLong()).isEqualTo(transaction.getId());
            assertThat(data.get("transactionRef").asText()).isEqualTo(transaction.getTransactionRef());
            assertThat(data.get("status").asText()).isEqualTo("SUCCESS");
        }

        assertThat(payForBooking(token, bookingId, UUID.randomUUID().toString()).getResponse().getStatus())
                .isEqualTo(409);

        Long secondSeat = availableSeatIds(1).get(0);
        holdSeat(token, TRIP_ID, secondSeat);
        Long secondBooking = createBooking(token, TRIP_ID, secondSeat, "Le Van C");
        assertThat(payForBooking(token, secondBooking, key).getResponse().getStatus()).isEqualTo(409);
        assertThat(paymentTransactionRepository.findByBookingId(secondBooking)).isEmpty();
        assertThat(bookingRepository.findById(secondBooking).orElseThrow().getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void concurrentPaymentsWithDifferentKeysOnlyChargeOnce() throws Exception {
        Long seat = availableSeatIds(1).get(0);
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, TRIP_ID, seat);
        Long bookingId = createBooking(token, TRIP_ID, seat, "Race Payment");

        String keyA = UUID.randomUUID().toString();
        String keyB = UUID.randomUUID().toString();
        List<MvcResult> results = runConcurrently(List.of(
                () -> payForBooking(token, bookingId, keyA),
                () -> payForBooking(token, bookingId, keyB)));
        assertThat(statuses(results)).containsExactlyInAnyOrder(200, 409);

        int winnerIndex = results.get(0).getResponse().getStatus() == 200 ? 0 : 1;
        String winnerKey = winnerIndex == 0 ? keyA : keyB;
        PaymentTransaction transaction = assertPaidOnce(bookingId, seat, winnerKey);
        assertThat(resultData(results.get(winnerIndex)).get("id").asLong()).isEqualTo(transaction.getId());
        assertThat(resultData(results.get(1 - winnerIndex)).get("code").asText()).isEqualTo("SEAT_CONFLICT");
    }

    @Test
    void expiredPaymentRacingWithNewHoldLeavesSeatWithNewOwner() throws Exception {
        Long seatId = availableSeatIds(1).get(0);
        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);
        holdSeat(tokenA, TRIP_ID, seatId);
        Long bookingId = createBooking(tokenA, TRIP_ID, seatId, "Expired Buyer");
        expireBookingAndHold(bookingId, seatId);

        String key = UUID.randomUUID().toString();
        List<MvcResult> results = runConcurrently(List.of(
                () -> payForBooking(tokenA, bookingId, key),
                () -> requestHold("/api/trip-seats/hold", tokenB, TRIP_ID, List.of(seatId))));
        assertThat(statuses(results)).containsExactly(409, 200);
        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(paymentTransactionRepository.findByBookingId(bookingId)).isEmpty();
        assertThat(ticketRepository.findByBookingId(bookingId)).singleElement()
                .satisfies(ticket -> assertThat(ticket.getStatus()).isEqualTo(TicketStatus.CANCELLED));
        assertThat(tripSeatRepository.findByTripId(TRIP_ID)).filteredOn(seat -> seat.getId().equals(seatId))
                .singleElement().satisfies(seat -> assertHeldBy(seat, USER_B));
    }

    @Test
    void expiredBookingPaymentRejectsWith409AndReleasesSeatForAnotherUser() throws Exception {
        TripSeat seat = tripSeatRepository.findById(availableSeatIds(1).get(0)).orElseThrow();

        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);

        holdSeat(tokenA, TRIP_ID, seat.getId());
        Long bookingAId = createBooking(tokenA, TRIP_ID, seat.getId(), "Expired User A");

        expireBookingAndHold(bookingAId, seat.getId());

        PaymentRequest payReq = new PaymentRequest();
        payReq.setBookingId(bookingAId);
        payReq.setPaymentMethod(PaymentMethod.MANUAL);

        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + tokenA)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isConflict());

        Booking reloadedBooking = bookingRepository.findById(bookingAId).orElseThrow();
        assertThat(reloadedBooking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertAvailable(tripSeatRepository.findById(seat.getId()).orElseThrow());
        assertThat(paymentTransactionRepository.findByBookingId(bookingAId)).isEmpty();

        List<Ticket> oldTickets = ticketRepository.findByBookingId(bookingAId);
        assertThat(oldTickets).singleElement()
                .satisfies(ticket -> assertThat(ticket.getStatus()).isEqualTo(TicketStatus.CANCELLED));

        // User B phải giữ, đặt và thanh toán được ngay ghế vừa giải phóng
        holdSeat(tokenB, TRIP_ID, seat.getId());
        Long bookingBId = createBooking(tokenB, TRIP_ID, seat.getId(), "New Winner B");

        PaymentRequest payReqB = new PaymentRequest();
        payReqB.setBookingId(bookingBId);
        payReqB.setPaymentMethod(PaymentMethod.VNPAY);
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReqB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    }

    @Test
    void stalePendingBookingAutoExpiresWhenAnotherUserHoldsSeatAndCancelAllowsResale() throws Exception {
        TripSeat seat = tripSeatRepository.findById(availableSeatIds(1).get(0)).orElseThrow();

        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);

        // Case 1: Đơn PENDING hết hạn nhưng scheduler chưa chạy -> User B gọi holdSeats vẫn chiếm lại được
        holdSeat(tokenA, TRIP_ID, seat.getId());
        Long expiredBookingId = createBooking(tokenA, TRIP_ID, seat.getId(), "Stale Pending A");

        expireBookingAndHold(expiredBookingId, seat.getId());

        holdSeat(tokenB, TRIP_ID, seat.getId());
        assertThat(bookingRepository.findById(expiredBookingId).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.EXPIRED);

        Long paidBookingBId = createBooking(tokenB, TRIP_ID, seat.getId(), "Active User B");

        PaymentRequest payB = new PaymentRequest();
        payB.setBookingId(paidBookingBId);
        payB.setPaymentMethod(PaymentMethod.MANUAL);
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payB)))
                .andExpect(status().isOk());

        // Scheduler chạy sẽ không ghi đè đơn PAID
        tripSeatService.releaseExpiredHolds();
        assertThat(bookingRepository.findById(paidBookingBId).orElseThrow().getStatus()).isEqualTo(BookingStatus.PAID);
        assertThat(tripSeatRepository.findById(seat.getId()).orElseThrow().getStatus()).isEqualTo(TripSeatStatus.BOOKED);

        // User A không có quyền xem, thanh toán hoặc hủy đơn của User B.
        mockMvc.perform(get("/api/bookings/" + paidBookingBId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        assertThat(payForBooking(tokenA, paidBookingBId, UUID.randomUUID().toString()).getResponse().getStatus())
                .isEqualTo(403);
        mockMvc.perform(delete("/api/bookings/" + paidBookingBId + "/cancel")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // Case 2: User B hủy đơn -> ghế mở lại AVAILABLE và User A đặt mua lại bình thường (uk_tickets_active_trip_seat không chặn vé CANCELLED)
        mockMvc.perform(delete("/api/bookings/" + paidBookingBId + "/cancel")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
        assertThat(tripSeatRepository.findById(seat.getId()).orElseThrow().getStatus()).isEqualTo(TripSeatStatus.AVAILABLE);

        holdSeat(tokenA, TRIP_ID, seat.getId());
        createBooking(tokenA, TRIP_ID, seat.getId(), "Resale Buyer A");
    }

    @Test
    void concurrentHoldsBySameUserOnDisjointSeatsCannotExceedPerTripLimit() throws Exception {
        // 2 request song song của cùng tài khoản, mỗi request 5 ghế khác nhau (giới hạn 8 ghế/chuyến).
        // Trước khi khóa dòng User, cả hai cùng đếm thấy 0 ghế đang giữ và cùng thành công -> giữ 10 ghế.
        List<Long> seats = availableSeatIds(FLIGHT_TRIP_ID, 10);
        String token = jwtTokenProvider.generateToken(USER_A);
        List<MvcResult> results = runConcurrently(List.of(
                () -> requestHold("/api/trip-seats/hold", token, FLIGHT_TRIP_ID, seats.subList(0, 5)),
                () -> requestHold("/api/trip-seats/hold", token, FLIGHT_TRIP_ID, seats.subList(5, 10))));

        assertThat(statuses(results)).containsExactlyInAnyOrder(200, 400);
        long heldByA = tripSeatRepository.findByTripId(FLIGHT_TRIP_ID).stream()
                .filter(ts -> ts.getStatus() == TripSeatStatus.HOLDING)
                .filter(ts -> ts.getLockedByUser() != null && USER_A.equals(ts.getLockedByUser().getEmail()))
                .count();
        assertThat(heldByA).isEqualTo(5);
    }

    @Test
    void databaseGuardAllowsOnlyOneActiveTicketPerTripSeat() throws Exception {
        Long seatId = availableSeatIds(1).get(0);
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, TRIP_ID, seatId);
        Long bookingId = createBooking(token, TRIP_ID, seatId, "Guard Owner");

        Booking booking = bookingRepository.findById(bookingId).orElseThrow();
        TripSeat seat = tripSeatRepository.findById(seatId).orElseThrow();
        Ticket duplicate = Ticket.builder()
                .ticketCode("TKDUP" + UUID.randomUUID().toString().substring(0, 8))
                .booking(booking)
                .tripSeat(seat)
                .passengerName("Duplicate")
                .price(BigDecimal.ONE)
                .status(TicketStatus.ACTIVE)
                .build();
        assertThatThrownBy(() -> ticketRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Vé đã hủy không chiếm chỗ: lưu thêm vé CANCELLED cho cùng ghế vẫn hợp lệ
        Ticket cancelled = Ticket.builder()
                .ticketCode("TKCAN" + UUID.randomUUID().toString().substring(0, 8))
                .booking(booking)
                .tripSeat(seat)
                .passengerName("Cancelled")
                .price(BigDecimal.ONE)
                .status(TicketStatus.CANCELLED)
                .build();
        ticketRepository.saveAndFlush(cancelled);
    }

    @Test
    void schedulerReleasesExpiredPlainHoldsButLeavesSeatsOfPendingBookings() throws Exception {
        List<Long> seats = availableSeatIds(2);
        Long plainHoldSeat = seats.get(0);
        Long bookedHoldSeat = seats.get(1);
        String token = jwtTokenProvider.generateToken(USER_A);

        holdSeat(token, TRIP_ID, plainHoldSeat);
        holdSeat(token, TRIP_ID, bookedHoldSeat);
        Long bookingId = createBooking(token, TRIP_ID, bookedHoldSeat, "Pending Buyer");

        // Cả 2 ghế quá hạn giữ, nhưng ghế thứ 2 còn vé ACTIVE của đơn PENDING chưa hết hạn
        LocalDateTime past = LocalDateTime.now().minusMinutes(1);
        for (Long id : seats) {
            TripSeat ts = tripSeatRepository.findById(id).orElseThrow();
            ts.setLockedUntil(past);
            tripSeatRepository.saveAndFlush(ts);
        }

        tripSeatService.releaseExpiredHolds();

        assertAvailable(tripSeatRepository.findById(plainHoldSeat).orElseThrow());
        assertThat(tripSeatRepository.findById(bookedHoldSeat).orElseThrow().getStatus())
                .isEqualTo(TripSeatStatus.HOLDING);
        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void schedulerExpiresPendingBookingAndReleasesTripSeatsToAvailable() throws Exception {
        Long seatId = availableSeatIds(1).get(0);
        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);
        holdSeat(tokenA, TRIP_ID, seatId);
        Long bookingId = createBooking(tokenA, TRIP_ID, seatId, "Scheduler Buyer");
        expireBookingAndHold(bookingId, seatId);

        tripSeatService.releaseExpiredHolds();

        assertThat(bookingRepository.findById(bookingId).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(ticketRepository.findByBookingId(bookingId)).singleElement()
                .satisfies(ticket -> assertThat(ticket.getStatus()).isEqualTo(TicketStatus.CANCELLED));
        assertAvailable(tripSeatRepository.findById(seatId).orElseThrow());

        holdSeat(tokenB, TRIP_ID, seatId);
        createBooking(tokenB, TRIP_ID, seatId, "Next Buyer");
    }

    private void expireBookingAndHold(Long bookingId, Long seatId) {
        LocalDateTime expiredAt = LocalDateTime.now().minusMinutes(1);
        Booking booking = bookingRepository.findById(bookingId).orElseThrow();
        booking.setExpiresAt(expiredAt);
        bookingRepository.saveAndFlush(booking);

        TripSeat seat = tripSeatRepository.findById(seatId).orElseThrow();
        seat.setLockedUntil(expiredAt);
        tripSeatRepository.saveAndFlush(seat);
    }

    private void holdSeat(String token, Long tripId, Long tripSeatId) throws Exception {
        MvcResult result = requestHold("/api/trip-seats/hold", token, tripId, List.of(tripSeatId));
        assertThat(result.getResponse().getStatus())
                .as(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo(200);
    }

    private MvcResult requestHold(String endpoint, String token, Long tripId, List<Long> tripSeatIds) throws Exception {
        HoldSeatsRequest request = new HoldSeatsRequest();
        request.setTripId(tripId);
        request.setTripSeatIds(tripSeatIds);
        return mockMvc.perform(post(endpoint)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
    }

    private Long createBooking(String token, Long tripId, Long tripSeatId, String passengerName) throws Exception {
        BookingRequest req = buildBookingRequest(tripId, tripSeatId, passengerName);
        MvcResult res = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        long bookingId = resultData(res).get("id").asLong();
        createdBookingIds.add(bookingId);
        return bookingId;
    }

    private BookingRequest buildBookingRequest(Long tripId, Long tripSeatId, String passengerName) {
        BookingRequest req = new BookingRequest();
        req.setTripId(tripId);
        req.setTripSeatIds(List.of(tripSeatId));
        BookingRequest.PassengerInfo info = new BookingRequest.PassengerInfo();
        info.setTripSeatId(tripSeatId);
        info.setPassengerName(passengerName);
        info.setPassengerPhone("0912345678");
        info.setPassengerIdCard("001099001122");
        req.setPassengers(List.of(info));
        return req;
    }

    private List<Long> availableSeatIds(int count) {
        return availableSeatIds(TRIP_ID, count);
    }

    private List<Long> availableSeatIds(long tripId, int count) {
        List<Long> seats = tripSeatRepository.findByTripIdAndStatus(tripId, TripSeatStatus.AVAILABLE).stream()
                .map(TripSeat::getId)
                .sorted()
                .limit(count)
                .toList();
        assertThat(seats).hasSize(count);
        tripSeatIdsToReset.addAll(seats);
        return seats;
    }

    private void assertOnlyOneHoldSucceeds(List<Long> seatsA, List<Long> seatsB, List<Long> sharedSeats)
            throws Exception {
        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);
        List<MvcResult> results = runConcurrently(List.of(
                () -> requestHold("/api/bookings/hold", tokenA, TRIP_ID, seatsA),
                () -> requestHold("/api/trip-seats/hold", tokenB, TRIP_ID, seatsB)));
        assertThat(statuses(results)).containsExactlyInAnyOrder(200, 409);

        boolean userAWon = results.get(0).getResponse().getStatus() == 200;
        JsonNode conflict = resultData(results.get(userAWon ? 1 : 0));
        assertThat(conflict.get("code").asText()).isEqualTo("SEAT_CONFLICT");
        List<Long> conflictingIds = new ArrayList<>();
        conflict.get("conflictingTripSeatIds").forEach(id -> conflictingIds.add(id.asLong()));
        assertThat(conflictingIds).containsExactlyInAnyOrderElementsOf(sharedSeats);

        String winner = userAWon ? USER_A : USER_B;
        List<Long> winningSeats = userAWon ? seatsA : seatsB;
        List<Long> losingSeats = userAWon ? seatsB : seatsA;
        List<TripSeat> reloaded = tripSeatRepository.findByTripId(TRIP_ID);
        assertThat(reloaded).filteredOn(seat -> winningSeats.contains(seat.getId()))
                .hasSize(winningSeats.size())
                .allSatisfy(seat -> assertHeldBy(seat, winner));
        List<Long> exclusiveLoserSeats = losingSeats.stream().filter(id -> !winningSeats.contains(id)).toList();
        assertThat(reloaded).filteredOn(seat -> exclusiveLoserSeats.contains(seat.getId()))
                .hasSize(exclusiveLoserSeats.size())
                .allSatisfy(this::assertAvailable);
    }

    private void assertHeldBy(TripSeat seat, String email) {
        assertThat(seat.getStatus()).isEqualTo(TripSeatStatus.HOLDING);
        assertThat(seat.getLockedByUser().getEmail()).isEqualTo(email);
        assertThat(seat.getLockedUntil()).isAfter(LocalDateTime.now());
    }

    private void assertAvailable(TripSeat seat) {
        assertThat(seat.getStatus()).isEqualTo(TripSeatStatus.AVAILABLE);
        assertThat(seat.getLockedByUser()).isNull();
        assertThat(seat.getLockedUntil()).isNull();
    }

    private PaymentTransaction assertPaidOnce(Long bookingId, Long seatId, String key) {
        List<PaymentTransaction> transactions = paymentTransactionRepository.findByBookingId(bookingId);
        assertThat(transactions).singleElement().satisfies(tx -> {
            assertThat(tx.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
            assertThat(tx.getIdempotencyKey()).isEqualTo(key);
        });
        Booking booking = bookingRepository.findById(bookingId).orElseThrow();
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PAID);
        assertThat(transactions.get(0).getAmount()).isEqualByComparingTo(booking.getTotalAmount());

        TripSeat seat = tripSeatRepository.findById(seatId).orElseThrow();
        assertThat(seat.getStatus()).isEqualTo(TripSeatStatus.BOOKED);
        assertThat(seat.getLockedByUser()).isNull();
        assertThat(seat.getLockedUntil()).isNull();
        assertThat(ticketRepository.findByBookingId(bookingId)).singleElement()
                .satisfies(ticket -> {
                    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.ACTIVE);
                    assertThat(ticket.getTripSeat().getId()).isEqualTo(seatId);
                });
        return transactions.get(0);
    }

    private MvcResult payForBooking(String token, Long bookingId, String key) throws Exception {
        PaymentRequest request = new PaymentRequest();
        request.setBookingId(bookingId);
        request.setPaymentMethod(PaymentMethod.VNPAY);
        return mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
    }

    private JsonNode resultData(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
    }

    private List<Integer> statuses(List<MvcResult> results) {
        return results.stream().map(result -> result.getResponse().getStatus()).toList();
    }

    private List<MvcResult> runConcurrently(List<Callable<MvcResult>> requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        CountDownLatch ready = new CountDownLatch(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<MvcResult>> futures = new ArrayList<>();
            for (Callable<MvcResult> request : requests) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    assertThat(start.await(5, TimeUnit.SECONDS)).as("start signal").isTrue();
                    return request.call();
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).as("all workers ready").isTrue();
            start.countDown();

            List<MvcResult> results = new ArrayList<>();
            for (Future<MvcResult> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).as("workers finished before cleanup").isTrue();
        }
    }
}
