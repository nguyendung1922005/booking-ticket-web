package com.ticketbooking.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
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

    /** Lịch giá ±3 ngày quanh ngày đã chọn (rỗng nếu không tìm theo đúng một ngày). */
    @Builder.Default
    private List<DateSuggestion> nearbyDates = List.of();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DateSuggestion {
        private LocalDate date;
        private long tripCount;
        private BigDecimal minPrice;
        private boolean selected;
    }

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
