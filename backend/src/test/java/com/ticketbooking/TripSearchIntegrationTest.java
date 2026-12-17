package com.ticketbooking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:trip_search_test;DB_CLOSE_DELAY=-1",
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
        "spring.sql.init.data-locations=classpath:trip-search-fixtures.sql",
        "logging.level.org.hibernate.SQL=OFF"
})
@AutoConfigureMockMvc
class TripSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousSearchWithoutRequestBodyReturnsScheduledTripsOnTheDefaultPage() throws Exception {
        mockMvc.perform(post("/api/trips/search/paged"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[*].id", contains(1, 2, 3, 4, 10, 11, 5, 6)))
                .andExpect(jsonPath("$.data.totalElements").value(10))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(8));
    }

    @Test
    void searchOptionsReturnCitiesAndVehicleCodes() throws Exception {
        mockMvc.perform(get("/api/trips/search-options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origins", containsInAnyOrder("Hà Nội", "TP. Hồ Chí Minh")))
                .andExpect(jsonPath("$.data.destinations", containsInAnyOrder("Hà Nội", "TP. Hồ Chí Minh", "Đà Nẵng")))
                .andExpect(jsonPath("$.data.vehicles[*].code", containsInAnyOrder("QA100", "QA200")))
                .andExpect(jsonPath("$.data.minPrice").value(280000))
                .andExpect(jsonPath("$.data.maxPrice").value(1500000));
    }

    @Test
    void singleDateIncludesBothDayBoundariesAndExcludesOtherRoutesAndStatuses() throws Exception {
        mockMvc.perform(get("/api/trips/search")
                        .param("origin", "  HA NOI  ")
                        .param("destination", "Sài Gòn")
                        .param("departureDate", "2035-06-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains(2, 3, 4, 5, 6, 7)));
    }

    @Test
    void dateRangeAndVehicleTypeFilterTripsTogether() throws Exception {
        searchPaged("""
                {"origin":"Hà Nội","destination":"hcm","vehicleType":"FLIGHT",
                 "departureDateFrom":"2035-06-15","departureDateTo":"2035-06-16"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(2, 4, 5, 6, 8)));
    }

    @ParameterizedTest
    @MethodSource("timeSlotResults")
    void timeSlotsChangeAtTheirAdvertisedHours(String slot, List<Integer> tripIds) throws Exception {
        mockMvc.perform(get("/api/trips/search/paged")
                        .param("origin", "Ha Noi")
                        .param("destination", "hcm")
                        .param("departureDate", "2035-06-15")
                        .param("departureTimeSlots", slot))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(tripIds.toArray(Integer[]::new))));
    }

    private static Stream<Arguments> timeSlotResults() {
        return Stream.of(
                Arguments.of("EARLY_MORNING", List.of(2, 3)),
                Arguments.of("MORNING", List.of(4)),
                Arguments.of("AFTERNOON", List.of(5)),
                Arguments.of("EVENING", List.of(6, 7))
        );
    }

    @Test
    void priceDurationAndSeatRequirementsApplyTogether() throws Exception {
        searchPaged("""
                {"minPrice":900000,"maxPrice":900000,"maxDurationMinutes":120,
                 "vehicleCode":" qa100 ","keyword":"hang khong","seatType":"VIP","minAvailableSeats":2}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(4)))
                .andExpect(jsonPath("$.data.content[0].availableSeats").value(3))
                .andExpect(jsonPath("$.data.content[0].availableVipSeats").value(2))
                .andExpect(jsonPath("$.data.content[0].availableStandardSeats").value(1));
    }

    @Test
    void explicitStatusTakesPrecedenceOverIncludingAllStatuses() throws Exception {
        searchPaged("""
                {"vehicleCode":"QA100","includeAllStatuses":true,"size":12}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(1, 2, 4, 9, 5, 6, 8)));

        searchPaged("""
                {"vehicleCode":"QA100","includeAllStatuses":true,"status":"DEPARTED"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(9)));
    }

    @Test
    void sortOrderRemainsStableAcrossPagesWhenPricesAreEqual() throws Exception {
        searchPaged("""
                {"vehicleType":"FLIGHT","sortBy":"price","sortDir":"asc","size":1,"page":0}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(4)))
                .andExpect(jsonPath("$.data.hasPrevious").value(false))
                .andExpect(jsonPath("$.data.hasNext").value(true));

        searchPaged("""
                {"vehicleType":"FLIGHT","sortBy":"price","sortDir":"asc","size":1,"page":1}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(5)))
                .andExpect(jsonPath("$.data.hasPrevious").value(true));
    }

    @Test
    void finalPageKeepsFacetCountsForAllMatches() throws Exception {
        searchPaged("""
                {"vehicleType":"BUS","sortBy":"price","sortDir":"desc","size":3,"page":1}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(10)))
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andExpect(jsonPath("$.data.hasPrevious").value(true))
                .andExpect(jsonPath("$.data.facets.busCount").value(4))
                .andExpect(jsonPath("$.data.facets.flightCount").value(0))
                .andExpect(jsonPath("$.data.facets.minPrice").value(280000))
                .andExpect(jsonPath("$.data.facets.maxPrice").value(450000))
                .andExpect(jsonPath("$.data.facets.timeSlotCounts.MORNING").value(2));
    }

    @Test
    void noMatchesReturnAnEmptyPageWithZeroCounts() throws Exception {
        searchPaged("""
                {"origin":"Huế","destination":"hcm"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.totalPages").value(0))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andExpect(jsonPath("$.data.facets.flightCount").value(0))
                .andExpect(jsonPath("$.data.facets.busCount").value(0));
    }

    @Test
    void scheduledTripsThatAlreadyDepartedAreHiddenUnlessAllStatusesRequested() throws Exception {
        searchPaged("""
                {"vehicleCode":"QA200","destination":"Đà Nẵng"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(10)));

        searchPaged("""
                {"vehicleCode":"QA200","destination":"Đà Nẵng","includeAllStatuses":true}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(12, 10)));
    }

    @ParameterizedTest
    @MethodSource("locationAliases")
    void abbreviationsAirportCodesAndCompactNamesMatchLocations(String origin, String destination,
                                                               List<Integer> tripIds) throws Exception {
        mockMvc.perform(get("/api/trips/search")
                        .param("origin", origin)
                        .param("destination", destination)
                        .param("departureDate", "2035-06-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains(tripIds.toArray(Integer[]::new))));
    }

    private static Stream<Arguments> locationAliases() {
        return Stream.of(
                Arguments.of("HN", "SGN", List.of(2, 3, 4, 5, 6, 7)),
                Arguments.of("hanoi", "Thành phố Hồ Chí Minh", List.of(2, 3, 4, 5, 6, 7)),
                Arguments.of("han", "dad", List.of(10)),
                Arguments.of("Sài Gòn", "Hà Nội", List.of(11))
        );
    }

    @Test
    void keywordMatchesEveryWordInAnyOrder() throws Exception {
        searchPaged("""
                {"keyword":"nẵng qa200"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(10)));

        searchPaged("""
                {"keyword":"qa200 hue"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void sortingByArrivalTimeOrdersEarliestArrivalFirst() throws Exception {
        searchPaged("""
                {"vehicleType":"BUS","sortBy":"arrivalTime","sortDir":"asc"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(10, 3, 11, 7)));
    }

    @Test
    void singleDateSearchReturnsNearbyDatePriceCalendarWithSameFilters() throws Exception {
        searchPaged("""
                {"origin":"Hà Nội","destination":"hcm","vehicleType":"FLIGHT","departureDate":"2035-06-15"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].id", contains(2, 4, 5, 6)))
                .andExpect(jsonPath("$.data.nearbyDates.length()").value(7))
                .andExpect(jsonPath("$.data.nearbyDates[0].date").value("2035-06-12"))
                .andExpect(jsonPath("$.data.nearbyDates[0].tripCount").value(0))
                .andExpect(jsonPath("$.data.nearbyDates[0].minPrice").doesNotExist())
                .andExpect(jsonPath("$.data.nearbyDates[2].date").value("2035-06-14"))
                .andExpect(jsonPath("$.data.nearbyDates[2].tripCount").value(1))
                .andExpect(jsonPath("$.data.nearbyDates[2].minPrice").value(1200000))
                .andExpect(jsonPath("$.data.nearbyDates[3].selected").value(true))
                .andExpect(jsonPath("$.data.nearbyDates[3].tripCount").value(4))
                .andExpect(jsonPath("$.data.nearbyDates[3].minPrice").value(900000))
                .andExpect(jsonPath("$.data.nearbyDates[4].tripCount").value(1))
                .andExpect(jsonPath("$.data.nearbyDates[4].minPrice").value(1100000));
    }

    @Test
    void dateRangeSearchDoesNotReturnNearbyDates() throws Exception {
        searchPaged("""
                {"departureDateFrom":"2035-06-15","departureDateTo":"2035-06-16"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nearbyDates").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"minPrice\":-1}",
            "{\"minPrice\":500000,\"maxPrice\":300000}",
            "{\"departureDateFrom\":\"2035-06-16\",\"departureDateTo\":\"2035-06-15\"}",
            "{\"departureDate\":\"15/06/2035\"}",
            "{\"departureTimeSlots\":[\"MIDNIGHT\"]}",
            "{\"vehicleType\":\"TRAIN\"}",
            "{\"minAvailableSeats\":0}",
            "{\"maxDurationMinutes\":0}",
            "{\"sortBy\":\"unknown\"}",
            "{\"sortDir\":\"sideways\"}",
            "{\"page\":-1}",
            "{\"size\":0}",
            "{\"size\":51}"
    })
    void invalidRequestsReturnBadRequest(String body) throws Exception {
        searchPaged(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    private ResultActions searchPaged(String body) throws Exception {
        return mockMvc.perform(post("/api/trips/search/paged")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
