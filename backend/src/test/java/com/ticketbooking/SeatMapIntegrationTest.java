package com.ticketbooking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.request.LoginRequest;
import com.ticketbooking.dto.request.UpdateSeatRequest;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.security.JwtTokenProvider;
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
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:seat_map_test;DB_CLOSE_DELAY=-1",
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
        "logging.level.org.hibernate.SQL=OFF"
})
@AutoConfigureMockMvc
class SeatMapIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private SeatRepository seatRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final List<Long> tripSeatIdsToReset = new ArrayList<>();
    private SeatSnapshot seatSnapshotToRestore;

    private record SeatSnapshot(Long seatId, SeatType seatType, BigDecimal extraPrice) {
    }

    @AfterEach
    void cleanUpMutatedState() {
        if (!tripSeatIdsToReset.isEmpty()) {
            List<TripSeat> seats = tripSeatRepository.findAllByIds(tripSeatIdsToReset);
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
        if (seatSnapshotToRestore != null) {
            Seat seat = seatRepository.findById(seatSnapshotToRestore.seatId()).orElse(null);
            if (seat != null) {
                seat.setSeatType(seatSnapshotToRestore.seatType());
                seat.setExtraPrice(seatSnapshotToRestore.extraPrice());
                seatRepository.save(seat);
                for (TripSeat ts : tripSeatRepository.findModifiableBySeatId(seat.getId())) {
                    ts.setFinalPrice(ts.getTrip().getBasePrice().add(seat.getExtraPrice()));
                    tripSeatRepository.save(ts);
                }
            }
            seatSnapshotToRestore = null;
        }
    }

    @Test
    void flightMapReturnsOrderedCoordinatesPricesAndSeatCounts() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/trip-seats/trip/7/map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.trip.id").value(7))
                .andExpect(jsonPath("$.data.rowCount").value(6))
                .andExpect(jsonPath("$.data.colCount").value(4))
                .andExpect(jsonPath("$.data.aisleAfterCol").value(1))
                .andExpect(jsonPath("$.data.trip.vehicleType").value("FLIGHT"))
                .andExpect(jsonPath("$.data.trip.totalSeats").value(24))
                .andExpect(jsonPath("$.data.availableCount").value(23))
                .andExpect(jsonPath("$.data.holdingCount").value(0))
                .andExpect(jsonPath("$.data.bookedCount").value(1))
                .andExpect(jsonPath("$.data.seats[0].seatNumber").value("A1"))
                .andExpect(jsonPath("$.data.seats[0].status").value("BOOKED"))
                .andExpect(jsonPath("$.data.seats[1].seatType").value("VIP"))
                .andExpect(jsonPath("$.data.seats[1].extraPrice").value(300000))
                .andExpect(jsonPath("$.data.seats[1].finalPrice").value(1450000))
                .andExpect(jsonPath("$.data.seats[8].seatType").value("STANDARD"))
                .andExpect(jsonPath("$.data.seats[8].finalPrice").value(1150000))
                .andReturn();

        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        JsonNode seats = data.get("seats");
        assertThat(seats.size()).isEqualTo(24);
        for (int i = 0; i < seats.size(); i++) {
            assertThat(seats.get(i).path("rowIndex").asInt(-1)).isEqualTo(i / 4);
            assertThat(seats.get(i).path("colIndex").asInt(-1)).isEqualTo(i % 4);
        }
    }

    @Test
    void busMapHasTwoColumnsAndMissingTripReturns404() throws Exception {
        mockMvc.perform(get("/api/trips/8/seat-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trip.vehicleType").value("BUS"))
                .andExpect(jsonPath("$.data.rowCount").value(2))
                .andExpect(jsonPath("$.data.colCount").value(2))
                .andExpect(jsonPath("$.data.aisleAfterCol").value(0))
                .andExpect(jsonPath("$.data.availableCount").value(4))
                .andExpect(jsonPath("$.data.seats.length()").value(4))
                .andExpect(jsonPath("$.data.seats[0].seatNumber").value("P01A"))
                .andExpect(jsonPath("$.data.seats[3].seatNumber").value("P02B"));

        mockMvc.perform(get("/api/trip-seats/trip/999999/map"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void expiredHoldAppearsAvailableAndCanBeHeldAgain() throws Exception {
        TripSeat seat = findAvailableSeatsOnTrip(7L, 1).get(0);
        tripSeatIdsToReset.add(seat.getId());
        seat.setStatus(TripSeatStatus.HOLDING);
        seat.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        tripSeatRepository.saveAndFlush(seat);

        MvcResult map = mockMvc.perform(get("/api/trip-seats/trip/7/map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableCount").value(23))
                .andExpect(jsonPath("$.data.holdingCount").value(0))
                .andReturn();
        JsonNode seats = objectMapper.readTree(map.getResponse().getContentAsByteArray()).path("data").path("seats");
        JsonNode expiredSeat = findSeatNodeById(seats, seat.getId());
        assertThat(expiredSeat.path("status").asText()).isEqualTo("AVAILABLE");
        assertThat(expiredSeat.path("lockedUntil").isNull()).isTrue();
        assertThat(expiredSeat.path("remainingHoldSeconds").isNull()).isTrue();

        HoldSeatsRequest request = new HoldSeatsRequest();
        request.setTripId(7L);
        request.setTripSeatIds(List.of(seat.getId()));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + jwtTokenProvider.generateToken("user@ticketbooking.vn"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("HOLDING"))
                .andExpect(jsonPath("$.data[0].heldByCurrentUser").value(true));
    }

    @Test
    void bookedSeatRejectsTheEntireHoldWithoutChangingAnAvailableSeat() throws Exception {
        TripSeat available = findAvailableSeatsOnTrip(7L, 1).get(0);
        TripSeat booked = tripSeatRepository.findByTripId(7L).stream()
                .filter(seat -> seat.getStatus() == TripSeatStatus.BOOKED)
                .findFirst().orElseThrow();
        tripSeatIdsToReset.add(available.getId());

        HoldSeatsRequest request = new HoldSeatsRequest();
        request.setTripId(7L);
        request.setTripSeatIds(List.of(available.getId(), booked.getId()));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + jwtTokenProvider.generateToken("user@ticketbooking.vn"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.conflictingTripSeatIds.length()").value(1))
                .andExpect(jsonPath("$.data.conflictingTripSeatIds[0]").value(booked.getId().intValue()));

        assertThat(tripSeatRepository.findById(available.getId()).orElseThrow().getStatus())
                .isEqualTo(TripSeatStatus.AVAILABLE);
        assertThat(tripSeatRepository.findById(booked.getId()).orElseThrow().getStatus())
                .isEqualTo(TripSeatStatus.BOOKED);
    }

    @Test
    void concurrentSeatHoldAllowsExactlyOneWinnerAndReturns409ConflictToLoser() throws Exception {
        TripSeat target = findAvailableSeatsOnTrip(7L, 1).get(0);
        tripSeatIdsToReset.add(target.getId());

        String tokenA = jwtTokenProvider.generateToken("user@ticketbooking.vn");
        String tokenB = jwtTokenProvider.generateToken("linh.tran@ticketbooking.vn");

        HoldSeatsRequest req = new HoldSeatsRequest();
        req.setTripId(7L);
        req.setTripSeatIds(List.of(target.getId()));
        String payload = objectMapper.writeValueAsString(req);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Integer> futureA = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/trip-seats/hold")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            });

            Future<Integer> futureB = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/bookings/hold")
                                .header("Authorization", "Bearer " + tokenB)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            });

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            int statusA = futureA.get(10, TimeUnit.SECONDS);
            int statusB = futureB.get(10, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(statusA, statusB);
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void holdVisibilityReleaseAndOwnHoldRefreshWorkCorrectly() throws Exception {
        List<TripSeat> freeSeats = findAvailableSeatsOnTrip(7L, 2);
        TripSeat seat1 = freeSeats.get(0);
        TripSeat seat2 = freeSeats.get(1);
        tripSeatIdsToReset.add(seat1.getId());
        tripSeatIdsToReset.add(seat2.getId());

        String tokenA = jwtTokenProvider.generateToken("user@ticketbooking.vn");
        String tokenB = jwtTokenProvider.generateToken("linh.tran@ticketbooking.vn");

        HoldSeatsRequest holdBySeatIds = new HoldSeatsRequest();
        holdBySeatIds.setTripId(7L);
        holdBySeatIds.setSeatIds(List.of(seat1.getSeat().getId(), seat2.getSeat().getId()));

        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdBySeatIds)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].heldByCurrentUser").value(true))
                .andExpect(jsonPath("$.data[0].remainingHoldSeconds").isNumber());

        // User A sees heldByCurrentUser=true and their own email; User B sees heldByCurrentUser=false and email masked
        MvcResult mapForA = mockMvc.perform(get("/api/trip-seats/trip/7/map")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myHeldCount").value(2))
                .andReturn();
        JsonNode seatsA = objectMapper.readTree(mapForA.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("data").get("seats");
        JsonNode seat1NodeA = findSeatNodeById(seatsA, seat1.getId());
        assertThat(seat1NodeA.get("heldByCurrentUser").asBoolean()).isTrue();
        assertThat(seat1NodeA.get("lockedByUserEmail").asText()).isEqualTo("user@ticketbooking.vn");

        MvcResult mapForB = mockMvc.perform(get("/api/trip-seats/trip/7/map")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myHeldCount").value(0))
                .andReturn();
        JsonNode seatsB = objectMapper.readTree(mapForB.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("data").get("seats");
        JsonNode seat1NodeB = findSeatNodeById(seatsB, seat1.getId());
        assertThat(seat1NodeB.get("heldByCurrentUser").asBoolean()).isFalse();
        assertThat(seat1NodeB.get("lockedByUserEmail").isNull()).isTrue();

        // User B trying to hold seat1 gets 409 Conflict with conflicting seat metadata
        HoldSeatsRequest holdB = new HoldSeatsRequest();
        holdB.setTripId(7L);
        holdB.setTripSeatIds(List.of(seat1.getId()));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdB)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data.code").value("SEAT_CONFLICT"))
                .andExpect(jsonPath("$.data.conflictingTripSeatIds[0]").value(seat1.getId()));

        // User A refreshing their own active hold succeeds
        HoldSeatsRequest refreshA = new HoldSeatsRequest();
        refreshA.setTripId(7L);
        refreshA.setTripSeatIds(List.of(seat1.getId()));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshA)))
                .andExpect(status().isOk());

        // User B cannot release User A's hold
        mockMvc.perform(post("/api/trip-seats/release")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(List.of(seat1.getId()))))
                .andExpect(status().isOk());
        assertThat(tripSeatRepository.findById(seat1.getId()).orElseThrow().getStatus())
                .isEqualTo(TripSeatStatus.HOLDING);

        // User A releases all holds on trip 7
        mockMvc.perform(delete("/api/trip-seats/trip/7/my-holds")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());
        assertThat(tripSeatRepository.findById(seat1.getId()).orElseThrow().getStatus())
                .isEqualTo(TripSeatStatus.AVAILABLE);
        assertThat(tripSeatRepository.findById(seat2.getId()).orElseThrow().getStatus())
                .isEqualTo(TripSeatStatus.AVAILABLE);
    }

    @Test
    void departedTripHoldAndExpiredBookingRejectWith409AndLockedUserRejected() throws Exception {
        String tokenA = jwtTokenProvider.generateToken("user@ticketbooking.vn");

        // Departed trip (ID 15) rejects seat holds with 409 Conflict
        TripSeat departedSeat = findAvailableSeatsOnTrip(15L, 1).get(0);
        HoldSeatsRequest departedReq = new HoldSeatsRequest();
        departedReq.setTripId(15L);
        departedReq.setTripSeatIds(List.of(departedSeat.getId()));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(departedReq)))
                .andExpect(status().isConflict());

        // Expired hold cannot be booked
        TripSeat expiredSeat = findAvailableSeatsOnTrip(7L, 1).get(0);
        tripSeatIdsToReset.add(expiredSeat.getId());
        expiredSeat.setStatus(TripSeatStatus.HOLDING);
        expiredSeat.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        tripSeatRepository.saveAndFlush(expiredSeat);

        BookingRequest bookingReq = new BookingRequest();
        bookingReq.setTripId(7L);
        bookingReq.setTripSeatIds(List.of(expiredSeat.getId()));
        BookingRequest.PassengerInfo p = new BookingRequest.PassengerInfo();
        p.setTripSeatId(expiredSeat.getId());
        p.setPassengerName("Test Passenger");
        bookingReq.setPassengers(List.of(p));

        mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookingReq)))
                .andExpect(status().isConflict());

        // Locked user cannot log in or hold seats
        LoginRequest lockedLogin = new LoginRequest();
        lockedLogin.setEmail("locked@ticketbooking.vn");
        lockedLogin.setPassword("password");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lockedLogin)))
                .andExpect(status().isUnauthorized());

        String lockedToken = jwtTokenProvider.generateToken("locked@ticketbooking.vn");
        TripSeat availableSeat = findAvailableSeatsOnTrip(7L, 1).get(0);
        HoldSeatsRequest holdReq = new HoldSeatsRequest();
        holdReq.setTripId(7L);
        holdReq.setTripSeatIds(List.of(availableSeat.getId()));

        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + lockedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").isNotEmpty());

        // Invalid token returns 401 JSON (not empty 403)
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer invalid.jwt.token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void adminCanListVehiclesAndUpdateSeatTierWhileUserIsForbidden() throws Exception {
        String userToken = jwtTokenProvider.generateToken("user@ticketbooking.vn");
        String adminToken = jwtTokenProvider.generateToken("admin@ticketbooking.vn");

        mockMvc.perform(get("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].code").isNotEmpty());

        Seat targetSeat = seatRepository.findByVehicleIdOrderByRowIndexAscColIndexAsc(1L).stream()
                .filter(s -> s.getSeatType() == SeatType.STANDARD)
                .findFirst()
                .orElseThrow();
        seatSnapshotToRestore = new SeatSnapshot(targetSeat.getId(), targetSeat.getSeatType(), targetSeat.getExtraPrice());

        UpdateSeatRequest updateReq = new UpdateSeatRequest();
        updateReq.setSeatType(SeatType.VIP);
        updateReq.setExtraPrice(new BigDecimal("250000.00"));

        mockMvc.perform(put("/api/admin/seats/" + targetSeat.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.seatType").value("VIP"))
                .andExpect(jsonPath("$.data.extraPrice").value(250000.0));
    }

    @Test
    void seatSuggestionsReturnAdjacentSeatsAndValidateInput() throws Exception {
        // VIP: A1 đã đặt nên cặp liền kề cùng phía lối đi rẻ nhất là A3-A4
        mockMvc.perform(get("/api/trip-seats/trip/7/suggestions").param("count", "2").param("seatType", "VIP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].seatNumber").value("A3"))
                .andExpect(jsonPath("$.data[1].seatNumber").value("A4"));

        // 3 khách trên máy bay 2-2: buộc vắt qua lối đi, ưu tiên hàng phổ thông rẻ nhất
        mockMvc.perform(get("/api/trip-seats/trip/7/suggestions").param("count", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].seatNumber").value("C1"))
                .andExpect(jsonPath("$.data[1].seatNumber").value("C2"))
                .andExpect(jsonPath("$.data[2].seatNumber").value("C3"));

        mockMvc.perform(get("/api/trip-seats/trip/7/suggestions").param("count", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/trip-seats/trip/7/suggestions").param("count", "9"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/trip-seats/trip/7/suggestions").param("count", "2").param("seatType", "BOGUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        mockMvc.perform(get("/api/trip-seats/trip/8/suggestions").param("count", "3").param("seatType", "VIP"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/trip-seats/trip/15/suggestions").param("count", "1"))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/trip-seats/trip/999999/suggestions").param("count", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void holdIsRejectedWhenUserWouldExceedMaxSeatsPerBooking() throws Exception {
        String token = jwtTokenProvider.generateToken("user@ticketbooking.vn");
        mockMvc.perform(get("/api/trip-seats/trip/7/map"))
                .andExpect(jsonPath("$.data.maxSeatsPerBooking").value(8));

        List<TripSeat> nine = findAvailableSeatsOnTrip(7L, 9);
        nine.forEach(ts -> tripSeatIdsToReset.add(ts.getId()));
        List<Long> nineIds = nine.stream().map(TripSeat::getId).toList();

        HoldSeatsRequest tooMany = new HoldSeatsRequest();
        tooMany.setTripId(7L);
        tooMany.setTripSeatIds(nineIds);
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooMany)))
                .andExpect(status().isBadRequest());

        HoldSeatsRequest firstSeven = new HoldSeatsRequest();
        firstSeven.setTripId(7L);
        firstSeven.setTripSeatIds(nineIds.subList(0, 7));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstSeven)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(7));

        // Đang giữ 7 ghế, giữ thêm 2 ghế khác sẽ vượt giới hạn 8
        HoldSeatsRequest twoMore = new HoldSeatsRequest();
        twoMore.setTripId(7L);
        twoMore.setTripSeatIds(nineIds.subList(7, 9));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(twoMore)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("tối đa 8")));
        assertThat(tripSeatRepository.findAllByIds(nineIds.subList(7, 9)))
                .allMatch(ts -> ts.getStatus() == TripSeatStatus.AVAILABLE);

        // Giữ lại chính các ghế đang giữ (làm mới hold) vẫn hợp lệ, không bị tính trùng
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstSeven)))
                .andExpect(status().isOk());
    }

    private List<TripSeat> findAvailableSeatsOnTrip(Long tripId, int count) {
        LocalDateTime now = LocalDateTime.now();
        List<TripSeat> seats = tripSeatRepository.findByTripId(tripId).stream()
                .filter(ts -> ts.getStatus() == TripSeatStatus.AVAILABLE
                        || (ts.getStatus() == TripSeatStatus.HOLDING
                        && ts.getLockedUntil() != null
                        && ts.getLockedUntil().isBefore(now)))
                .limit(count)
                .toList();
        assertThat(seats).hasSize(count);
        return seats;
    }

    private JsonNode findSeatNodeById(JsonNode seatsArray, Long id) {
        for (JsonNode node : seatsArray) {
            if (node.get("id").asLong() == id) {
                return node;
            }
        }
        throw new AssertionError("Seat node not found for id " + id);
    }
}
