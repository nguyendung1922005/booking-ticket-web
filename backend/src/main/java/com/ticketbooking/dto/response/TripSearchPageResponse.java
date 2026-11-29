package com.ticketbooking.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripSearchPageResponse {
    private List<TripResponse> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean hasNext;
    private boolean hasPrevious;
    private SearchFacets facets;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchFacets {
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
        private long flightCount;
        private long busCount;
        private Map<String, Long> timeSlotCounts;
    }
}
