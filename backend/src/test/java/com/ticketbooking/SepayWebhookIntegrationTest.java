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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sepay_webhook_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.mode=always",
        "spring.sql.init.continue-on-error=false",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.data-locations=classpath:seat-map-fixtures.sql",
        "logging.level.org.hibernate.SQL=OFF",
        "app.sepay.api-key=test-sepay-secret-key"
})
@AutoConfigureMockMvc
class SepayWebhookIntegrationTest {

    private static final long TRIP_ID = 8L;
    private static final String API_KEY_HEADER = "Apikey test-sepay-secret-key";
    private static final String USER_A = "user@ticketbooking.vn";
    private static final String USER_B = "linh.tran@ticketbooking.vn";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TripSeatRepository tripSeatRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private TicketRepository ticketRepository;
    @Autowired private PaymentTransactionRepository paymentTransactionRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private TripSeatService tripSeatService;

    private final List<Long> createdBookingIds = new ArrayList<>();
    private final Set<Long> tripSeatIdsToReset = new HashSet<>();

    @AfterEach
    void cleanUp() {
        for (Long bookingId : createdBookingIds) {
            paymentTransactionRepository.deleteAll(paymentTransactionRepository.findByBookingId(bookingId));
            ticketRepository.deleteAll(ticketRepository.findByBookingId(bookingId));
            bookingRepository.findById(bookingId).ifPresent(bookingRepository::delete);
        }
        createdBookingIds.clear();
        if (!tripSeatIdsToReset.isEmpty()) {
            List<TripSeat> seats = tripSeatRepository.findAllByIds(new ArrayList<>(tripSeatIdsToReset));
            for (TripSeat ts : seats) {
                ts.setStatus(TripSeatStatus.AVAILABLE);
                ts.setLockedByUser(null);
                ts.setLockedUntil(null);
            }
            tripSeatRepository.saveAll(seats);
            tripSeatIdsToReset.clear();
        }
    }

    @Test
    void webhookRejectsMissingOrWrongApiKey() throws Exception {
        String body = webhookBody(1L, "REF-X", "BK12345678", 1000, "in");
        mockMvc.perform(post("/api/payments/sepay-webhook")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/payments/sepay-webhook")
                        .header("Authorization", "Apikey wrong-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/payments/sepay-webhook")
                        .header("Authorization", "Bearer test-sepay-secret-key")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validWebhookMarksBookingPaidAndBooksSeats() throws Exception {
        Long seatId = availableSeatId();
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, seatId);
        Booking booking = createBooking(token, seatId, "Sepay Buyer");
        String code = booking.getBookingCode();

        mockMvc.perform(get("/api/bookings/" + code + "/status").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        MvcResult result = sendWebhook(11001L, "FT-11001", "Thanh toan " + code + " cam on",
                booking.getTotalAmount(), "in");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode body = json(result);
        assertThat(body.get("processed").asBoolean()).isTrue();
        assertThat(body.get("duplicate").asBoolean()).isFalse();

        Booking reloaded = bookingRepository.findById(booking.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(BookingStatus.PAID);
        assertThat(tripSeatRepository.findById(seatId).orElseThrow().getStatus()).isEqualTo(TripSeatStatus.BOOKED);
        assertThat(paymentTransactionRepository.findByBookingId(booking.getId())).singleElement().satisfies(tx -> {
            assertThat(tx.getPaymentMethod()).isEqualTo(PaymentMethod.SEPAY);
            assertThat(tx.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        });
        assertThat(ticketRepository.findByBookingId(booking.getId())).singleElement()
                .satisfies(t -> assertThat(t.getStatus()).isEqualTo(TicketStatus.ACTIVE));

        mockMvc.perform(get("/api/bookings/" + code + "/status").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.transactionRef").value("FT-11001"))
                .andExpect(jsonPath("$.data.paidAt").isNotEmpty());
    }

    @Test
    void duplicateWebhookIsIdempotentBySepayIdAndReferenceCode() throws Exception {
        Long seatId = availableSeatId();
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, seatId);
        Booking booking = createBooking(token, seatId, "Idempotent Buyer");

        sendWebhook(12001L, "FT-12001", booking.getBookingCode(), booking.getTotalAmount(), "in");

        MvcResult sameId = sendWebhook(12001L, "FT-12001", booking.getBookingCode(), booking.getTotalAmount(), "in");
        assertThat(sameId.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(sameId).get("duplicate").asBoolean()).isTrue();

        MvcResult sameRef = sendWebhook(12002L, "FT-12001", booking.getBookingCode(), booking.getTotalAmount(), "in");
        assertThat(sameRef.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(sameRef).get("duplicate").asBoolean()).isTrue();

        assertThat(paymentTransactionRepository.findByBookingId(booking.getId())).hasSize(1);
        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.PAID);
    }

    @Test
    void underpaymentIsRecordedAsFailedAndKeepsHold() throws Exception {
        Long seatId = availableSeatId();
        String token = jwtTokenProvider.generateToken(USER_A);
        holdSeat(token, seatId);
        Booking booking = createBooking(token, seatId, "Short Payer");

        MvcResult result = sendWebhook(13001L, "FT-13001", booking.getBookingCode(),
                booking.getTotalAmount().subtract(BigDecimal.ONE), "in");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(result).get("processed").asBoolean()).isFalse();

        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(tripSeatRepository.findById(seatId).orElseThrow().getStatus()).isEqualTo(TripSeatStatus.HOLDING);
        assertThat(paymentTransactionRepository.findByBookingId(booking.getId())).singleElement()
                .satisfies(tx -> assertThat(tx.getStatus()).isEqualTo(PaymentStatus.FAILED));
    }

    @Test
    void lateTransferAfterSeatTakenByAnotherBuyerMarksRefundNeededWithoutTouchingSeat() throws Exception {
        Long seatId = availableSeatId();
        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);
        holdSeat(tokenA, seatId);
        Booking bookingA = createBooking(tokenA, seatId, "Late Payer A");

        LocalDateTime past = LocalDateTime.now().minusMinutes(1);
        Booking stale = bookingRepository.findById(bookingA.getId()).orElseThrow();
        stale.setExpiresAt(past);
        bookingRepository.saveAndFlush(stale);
        TripSeat staleSeat = tripSeatRepository.findById(seatId).orElseThrow();
        staleSeat.setLockedUntil(past);
        tripSeatRepository.saveAndFlush(staleSeat);
        tripSeatService.releaseExpiredHolds();
        assertThat(bookingRepository.findById(bookingA.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.EXPIRED);

        holdSeat(tokenB, seatId);
        Booking bookingB = createBooking(tokenB, seatId, "Winner B");
        PaymentRequest pay = new PaymentRequest();
        pay.setBookingId(bookingB.getId());
        pay.setPaymentMethod(PaymentMethod.MANUAL);
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pay)))
                .andExpect(status().isOk());

        MvcResult result = sendWebhook(14001L, "FT-14001", bookingA.getBookingCode(), bookingA.getTotalAmount(), "in");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(result).get("bookingStatus").asText()).isEqualTo("REFUND_NEEDED");

        Booking reloadedA = bookingRepository.findById(bookingA.getId()).orElseThrow();
        assertThat(reloadedA.getStatus()).isEqualTo(BookingStatus.REFUND_NEEDED);
        assertThat(reloadedA.getNote()).isNotBlank();
        assertThat(paymentTransactionRepository.findByBookingId(bookingA.getId())).singleElement().satisfies(tx -> {
            assertThat(tx.getPaymentMethod()).isEqualTo(PaymentMethod.SEPAY);
            assertThat(tx.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        });
        assertThat(tripSeatRepository.findById(seatId).orElseThrow().getStatus()).isEqualTo(TripSeatStatus.BOOKED);
        List<Ticket> activeTickets = ticketRepository.findActiveByTripSeatIdsWithDetails(List.of(seatId));
        assertThat(activeTickets).singleElement()
                .satisfies(t -> assertThat(t.getBooking().getId()).isEqualTo(bookingB.getId()));
        assertThat(bookingRepository.findById(bookingB.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.PAID);

        mockMvc.perform(get("/api/bookings/" + bookingA.getBookingCode() + "/status")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUND_NEEDED"));
    }

    @Test
    void outgoingTransferIsIgnored() throws Exception {
        MvcResult result = sendWebhook(15001L, "FT-15001", "BK12345678", new BigDecimal("1000"), "out");
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(result).get("processed").asBoolean()).isFalse();
        assertThat(paymentTransactionRepository.findByTransactionRef("FT-15001")).isEmpty();
    }

    @Test
    void bookingStatusEndpointRequiresOwnerAndAuthentication() throws Exception {
        Long seatId = availableSeatId();
        String tokenA = jwtTokenProvider.generateToken(USER_A);
        String tokenB = jwtTokenProvider.generateToken(USER_B);
        holdSeat(tokenA, seatId);
        Booking booking = createBooking(tokenA, seatId, "Owner A");

        mockMvc.perform(get("/api/bookings/" + booking.getBookingCode() + "/status")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bookings/" + booking.getBookingCode() + "/status"))
                .andExpect(status().isUnauthorized());
    }

    private MvcResult sendWebhook(long id, String ref, String content, BigDecimal amount, String type) throws Exception {
        return mockMvc.perform(post("/api/payments/sepay-webhook")
                        .header("Authorization", API_KEY_HEADER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody(id, ref, content, amount, type)))
                .andReturn();
    }

    private String webhookBody(long id, String ref, String content, long amount, String type) throws Exception {
        return webhookBody(id, ref, content, BigDecimal.valueOf(amount), type);
    }

    private String webhookBody(long id, String ref, String content, BigDecimal amount, String type) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("gateway", "MBBank");
        payload.put("transactionDate", "2026-12-17 02:00:00");
        payload.put("accountNumber", "0000000000");
        payload.put("code", null);
        payload.put("content", content);
        payload.put("transferType", type);
        payload.put("transferAmount", amount);
        payload.put("accumulated", 0);
        payload.put("subAccount", null);
        payload.put("referenceCode", ref);
        payload.put("description", "BankAPINotify " + content);
        return objectMapper.writeValueAsString(payload);
    }

    private Long availableSeatId() {
        Long seat = tripSeatRepository.findByTripIdAndStatus(TRIP_ID, TripSeatStatus.AVAILABLE).stream()
                .map(TripSeat::getId).sorted().findFirst().orElseThrow();
        tripSeatIdsToReset.add(seat);
        return seat;
    }

    private void holdSeat(String token, Long tripSeatId) throws Exception {
        HoldSeatsRequest request = new HoldSeatsRequest();
        request.setTripId(TRIP_ID);
        request.setTripSeatIds(List.of(tripSeatId));
        MvcResult res = mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        assertThat(res.getResponse().getStatus())
                .as(res.getResponse().getContentAsString(StandardCharsets.UTF_8)).isEqualTo(200);
    }

    private Booking createBooking(String token, Long tripSeatId, String passengerName) throws Exception {
        BookingRequest req = new BookingRequest();
        req.setTripId(TRIP_ID);
        req.setTripSeatIds(List.of(tripSeatId));
        BookingRequest.PassengerInfo info = new BookingRequest.PassengerInfo();
        info.setTripSeatId(tripSeatId);
        info.setPassengerName(passengerName);
        req.setPassengers(List.of(info));
        MvcResult res = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = json(res).get("data");
        assertThat(data.get("expiresAt").asText()).isNotBlank();
        long id = data.get("id").asLong();
        createdBookingIds.add(id);
        return bookingRepository.findById(id).orElseThrow();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
