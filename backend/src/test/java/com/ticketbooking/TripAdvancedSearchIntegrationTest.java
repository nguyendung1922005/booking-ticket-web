package com.ticketbooking;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.service.TripService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Dùng H2 riêng với dữ liệu cố định; không có cấu hình này test sẽ chạy vào
// MySQL dev (profile "dev") và kết quả phụ thuộc dữ liệu đang có trên máy.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:trip_advanced_search_test;DB_CLOSE_DELAY=-1",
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
        "spring.sql.init.data-locations=classpath:trip-advanced-search-fixtures.sql",
        "logging.level.org.hibernate.SQL=OFF"
})
@AutoConfigureMockMvc
class TripAdvancedSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TripService tripService;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Test
    void publicEndpointsAllowUnauthenticatedAccessAndReturnOptions() throws Exception {
        MvcResult optionsResult = mockMvc.perform(get("/api/trips/search-options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.origins").isArray())
                .andExpect(jsonPath("$.data.popularRoutes").isArray())
                .andExpect(jsonPath("$.data.vehicles").isArray())
                .andReturn();

        JsonNode optionsData = objectMapper.readTree(optionsResult.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        assertThat(optionsData.get("origins").size()).isGreaterThanOrEqualTo(3);
        assertThat(optionsData.get("vehicles").size()).isGreaterThanOrEqualTo(5);

        mockMvc.perform(post("/api/trips/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());

        mockMvc.perform(get("/api/trips/search")
                        .param("vehicleType", "FLIGHT")
                        .param("sortBy", "price")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void accentInsensitiveAndAliasSearchWorksAcrossVietnameseLocations() throws Exception {
        TripSearchRequest req = TripSearchRequest.builder()
                .origin("Ha Noi")
                .destination("hcm")
                .build();

        MvcResult result = mockMvc.perform(post("/api/trips/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        assertThat(items.size()).isGreaterThanOrEqualTo(3);
        for (JsonNode item : items) {
            assertThat(item.get("origin").asText()).isEqualTo("Hà Nội");
            assertThat(item.get("destination").asText()).isEqualTo("TP. Hồ Chí Minh");
            assertThat(item.get("status").asText()).isEqualTo("SCHEDULED");
        }

        TripSearchRequest daNangReq = TripSearchRequest.builder()
                .destination("Da Nang")
                .build();

        MvcResult daNangResult = mockMvc.perform(post("/api/trips/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(daNangReq)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode daNangItems = objectMapper.readTree(daNangResult.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        assertThat(daNangItems.size()).isGreaterThanOrEqualTo(2);
        for (JsonNode item : daNangItems) {
            assertThat(item.get("destination").asText()).isEqualTo("Đà Nẵng");
        }
    }

    @Test
    void multiCriteriaFiltersSortAndPaginationWorkCorrectly() throws Exception {
        TripSearchRequest pagedReq = TripSearchRequest.builder()
                .vehicleType(VehicleType.FLIGHT)
                .departureTimeSlots(List.of("MORNING", "AFTERNOON"))
                .seatType(SeatType.VIP)
                .minAvailableSeats(2)
                .minPrice(800000.0)
                .maxPrice(2200000.0)
                .maxDurationMinutes(150)
                .sortBy("price")
                .sortDir("asc")
                .page(0)
                .size(3)
                .build();

        MvcResult res = mockMvc.perform(post("/api/trips/search/paged")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pagedReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(3))
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        JsonNode content = data.get("content");
        assertThat(content.size()).isGreaterThanOrEqualTo(2);

        double previousPrice = -1;
        for (JsonNode trip : content) {
            assertThat(trip.get("vehicleType").asText()).isEqualTo("FLIGHT");
            assertThat(trip.get("availableVipSeats").asInt()).isGreaterThanOrEqualTo(2);
            assertThat(trip.get("durationMinutes").asInt()).isLessThanOrEqualTo(150);

            double price = trip.get("basePrice").asDouble();
            assertThat(price).isBetween(800000.0, 2200000.0);
            assertThat(price).isGreaterThanOrEqualTo(previousPrice);
            previousPrice = price;

            int hour = LocalDateTime.parse(trip.get("departureTime").asText()).getHour();
            assertThat(hour).isBetween(6, 17);
        }
    }

    @Test
    void keywordVehicleCodeAndStatusFilterWork() throws Exception {
        TripSearchRequest keywordReq = TripSearchRequest.builder()
                .keyword("Vietnam Airlines")
                .build();

        var vnTrips = tripService.searchTrips(keywordReq);
        assertThat(vnTrips).isNotEmpty();
        assertThat(vnTrips).allMatch(t -> t.getVehicleCode().equals("VN210"));

        var defaultTrips = tripService.searchTrips(new TripSearchRequest());
        assertThat(defaultTrips).allMatch(t -> t.getStatus() == TripStatus.SCHEDULED);

        var departedOnly = tripService.searchTrips(TripSearchRequest.builder()
                .status(TripStatus.DEPARTED)
                .build());
        assertThat(departedOnly).isNotEmpty();
        assertThat(departedOnly).allMatch(t -> t.getStatus() == TripStatus.DEPARTED);
    }

    @Test
    void invalidRangesAndParametersReturnBadRequest() throws Exception {
        TripSearchRequest badPrice = TripSearchRequest.builder()
                .minPrice(2000000.0)
                .maxPrice(500000.0)
                .build();

        mockMvc.perform(post("/api/trips/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badPrice)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        TripSearchRequest badDates = TripSearchRequest.builder()
                .departureDateFrom(LocalDate.now().plusDays(5))
                .departureDateTo(LocalDate.now().plusDays(1))
                .build();

        mockMvc.perform(post("/api/trips/search/paged")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badDates)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        TripSearchRequest badSlot = TripSearchRequest.builder()
                .departureTimeSlots(List.of("MIDNIGHT_EXPRESS"))
                .build();

        mockMvc.perform(post("/api/trips/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badSlot)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @Transactional
    void expiredHoldingSeatsAreCountedAsAvailableWhileActiveHoldsAreExcluded() {
        List<TripSeat> availableSeats = tripSeatRepository.findByTripId(3L).stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE)
                .toList();
        assertThat(availableSeats.size()).isGreaterThanOrEqualTo(2);

        int initialAvailable = tripService.getTripById(3L).getAvailableSeats();

        TripSeat activeHold = availableSeats.get(0);
        activeHold.setStatus(TripSeatStatus.HOLDING);
        activeHold.setLockedUntil(LocalDateTime.now().plusMinutes(5));

        TripSeat expiredHold = availableSeats.get(1);
        expiredHold.setStatus(TripSeatStatus.HOLDING);
        expiredHold.setLockedUntil(LocalDateTime.now().minusMinutes(5));

        tripSeatRepository.saveAndFlush(activeHold);
        tripSeatRepository.saveAndFlush(expiredHold);

        int updatedAvailable = tripService.getTripById(3L).getAvailableSeats();
        assertThat(updatedAvailable).isEqualTo(initialAvailable - 1);
    }

    @Test
    void seatMapEndpointLoadsSeatsWithoutLazyInitializationError() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/trip-seats/trip/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andReturn();

        JsonNode seats = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        assertThat(seats.size()).isEqualTo(24);
        assertThat(seats.get(0).get("seatNumber").asText()).isNotBlank();
        assertThat(seats.get(0).get("rowIndex").asInt()).isEqualTo(0);
    }
}
