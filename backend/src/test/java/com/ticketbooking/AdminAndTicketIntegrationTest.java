package com.ticketbooking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketbooking.dto.request.BookingRequest;
import com.ticketbooking.dto.request.HoldSeatsRequest;
import com.ticketbooking.dto.request.PaymentRequest;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.PaymentMethod;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:admin_ticket_test;DB_CLOSE_DELAY=-1",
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
class AdminAndTicketIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@ticketbooking.vn";
    private static final String USER_EMAIL = "user@ticketbooking.vn";
    private static final String OTHER_USER_EMAIL = "linh.tran@ticketbooking.vn";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void restartH2IdentitySequences() {
        jdbcTemplate.execute("ALTER TABLE routes ALTER COLUMN route_id RESTART WITH 100");
        jdbcTemplate.execute("ALTER TABLE vehicles ALTER COLUMN vehicle_id RESTART WITH 100");
        jdbcTemplate.execute("ALTER TABLE trips ALTER COLUMN trip_id RESTART WITH 100");
    }

    @Test
    void nonAdminCannotAccessAdminEndpoints() throws Exception {
        String userToken = jwtTokenProvider.generateToken(USER_EMAIL);
        mockMvc.perform(get("/api/admin/routes")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test","code":"TST01","type":"BUS","totalSeats":10}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCrudRouteVehicleTripWorksWithConflictGuardsAndPriceSync() throws Exception {
        String adminToken = jwtTokenProvider.generateToken(ADMIN_EMAIL);

        // 1. Create Route
        MvcResult routeRes = mockMvc.perform(post("/api/admin/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origin":"Cần Thơ","destination":"Phú Quốc","durationMinutes":90}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").value("Cần Thơ"))
                .andExpect(jsonPath("$.data.destination").value("Phú Quốc"))
                .andReturn();
        long routeId = readData(routeRes).get("id").asLong();

        // Duplicate route blocked
        mockMvc.perform(post("/api/admin/routes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origin":"cần thơ","destination":"phú quốc","durationMinutes":95}
                                """))
                .andExpect(status().isConflict());

        // 2. Create Vehicle (auto generates 8 seats, 1 VIP row x 4 cols)
        MvcResult vehicleRes = mockMvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"ATR 72 Test","code":"AT072","type":"FLIGHT","totalSeats":8,"columns":4,"vipRows":1,"vipExtraPrice":150000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("AT072"))
                .andExpect(jsonPath("$.data.vipSeatCount").value(4))
                .andExpect(jsonPath("$.data.standardSeatCount").value(4))
                .andReturn();
        long vehicleId = readData(vehicleRes).get("id").asLong();

        mockMvc.perform(get("/api/seats/vehicle/" + vehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(8));

        // 3. Create Trip
        MvcResult tripRes = mockMvc.perform(post("/api/admin/trips")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"routeId":%d,"vehicleId":%d,"departureTime":"2030-05-01T08:00:00","basePrice":900000}
                                """, routeId, vehicleId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.arrivalTime").value("2030-05-01T09:30:00"))
                .andExpect(jsonPath("$.data.availableSeats").value(8))
                .andExpect(jsonPath("$.data.minSeatPrice").value(900000))
                .andExpect(jsonPath("$.data.maxSeatPrice").value(1050000))
                .andReturn();
        long tripId = readData(tripRes).get("id").asLong();

        // Cannot delete route or vehicle while referenced by trip
        mockMvc.perform(delete("/api/admin/routes/" + routeId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/admin/vehicles/" + vehicleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // 4. Update Trip basePrice -> syncs TripSeat prices
        mockMvc.perform(put("/api/admin/trips/" + tripId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"basePrice":1000000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.basePrice").value(1000000))
                .andExpect(jsonPath("$.data.minSeatPrice").value(1000000))
                .andExpect(jsonPath("$.data.maxSeatPrice").value(1150000));

        // 5. Delete unused trip -> then vehicle -> then route
        mockMvc.perform(delete("/api/admin/trips/" + tripId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/vehicles/" + vehicleId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/routes/" + routeId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void ticketPdfExportSingleCancelAndAdminStatsWorkEndToEnd() throws Exception {
        String userToken = jwtTokenProvider.generateToken(USER_EMAIL);
        String otherToken = jwtTokenProvider.generateToken(OTHER_USER_EMAIL);
        String adminToken = jwtTokenProvider.generateToken(ADMIN_EMAIL);

        List<TripSeat> seats = tripSeatRepository.findByTripId(7L).stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE)
                .toList();
        TripSeat seat1 = seats.get(0);
        TripSeat seat2 = seats.get(1);

        // Hold 2 seats
        HoldSeatsRequest holdReq = new HoldSeatsRequest();
        holdReq.setTripId(7L);
        holdReq.setTripSeatIds(List.of(seat1.getId(), seat2.getId()));
        mockMvc.perform(post("/api/trip-seats/hold")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holdReq)))
                .andExpect(status().isOk());

        // Create booking with 2 passengers
        BookingRequest.PassengerInfo p1 = new BookingRequest.PassengerInfo();
        p1.setTripSeatId(seat1.getId());
        p1.setPassengerName("Nguyễn Văn Test");
        p1.setPassengerPhone("0912345678");
        p1.setPassengerIdCard("001099001122");

        BookingRequest.PassengerInfo p2 = new BookingRequest.PassengerInfo();
        p2.setTripSeatId(seat2.getId());
        p2.setPassengerName("Trần Thị Test");
        p2.setPassengerPhone("0987654321");
        p2.setPassengerIdCard("001099001133");

        BookingRequest bookingReq = new BookingRequest();
        bookingReq.setTripId(7L);
        bookingReq.setTripSeatIds(List.of(seat1.getId(), seat2.getId()));
        bookingReq.setPassengers(List.of(p1, p2));

        MvcResult bookRes = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookingReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tickets.length()").value(2))
                .andReturn();

        JsonNode bookingData = readData(bookRes);
        long bookingId = bookingData.get("id").asLong();
        long ticket1Id = bookingData.get("tickets").get(0).get("id").asLong();
        String ticket1Code = bookingData.get("tickets").get(0).get("ticketCode").asText();
        long ticket2Id = bookingData.get("tickets").get(1).get("id").asLong();

        // Unpaid booking PDF export is rejected
        mockMvc.perform(get("/api/tickets/" + ticket1Id + "/pdf")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isConflict());

        // Pay booking
        PaymentRequest payReq = new PaymentRequest();
        payReq.setBookingId(bookingId);
        payReq.setPaymentMethod(PaymentMethod.VNPAY);
        String idemKey = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + userToken)
                        .header("Idempotency-Key", idemKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));

        // Owner can fetch my tickets, lookup by code, and download PDF
        mockMvc.perform(get("/api/tickets/my")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        mockMvc.perform(get("/api/tickets/code/" + ticket1Code)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(ticket1Id));

        MvcResult pdfRes = mockMvc.perform(get("/api/tickets/" + ticket1Id + "/pdf")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        // Other user is forbidden
        mockMvc.perform(get("/api/tickets/" + ticket1Id + "/pdf")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Cancel 1st ticket -> booking stays PAID, totalAmount halved, seat1 released
        mockMvc.perform(delete("/api/tickets/" + ticket1Id + "/cancel")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookings/" + bookingId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.totalAmount").value(seat2.getFinalPrice().doubleValue()));

        // Admin stats & payments reflect active ticket & transaction
        String today = LocalDate.now().toString();
        mockMvc.perform(get("/api/admin/stats")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", today)
                        .param("to", today))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paidBookingCount").value(1))
                .andExpect(jsonPath("$.data.activeTicketCount").value(1))
                .andExpect(jsonPath("$.data.cancelledTicketCount").value(1))
                .andExpect(jsonPath("$.data.totalRevenue").value(seat2.getFinalPrice().doubleValue()));

        mockMvc.perform(get("/api/admin/payments")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(get("/api/admin/bookings")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        // Cancel 2nd ticket -> booking becomes CANCELLED
        mockMvc.perform(delete("/api/tickets/" + ticket2Id + "/cancel")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookings/" + bookingId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    private JsonNode readData(MvcResult result) throws Exception {
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content).get("data");
    }
}
