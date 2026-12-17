package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SeatSuggestionEngineTest {

    /** Lưới 4 hàng x 4 cột, lối đi sau cột 1; hàng 0 là VIP. */
    private static List<TripSeatResponse> grid(Set<String> unavailable) {
        List<TripSeatResponse> seats = new ArrayList<>();
        long id = 1;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                String number = (char) ('A' + r) + String.valueOf(c + 1);
                boolean vip = r == 0;
                seats.add(TripSeatResponse.builder()
                        .id(id++)
                        .seatNumber(number)
                        .rowIndex(r)
                        .colIndex(c)
                        .seatType(vip ? SeatType.VIP : SeatType.STANDARD)
                        .finalPrice(new BigDecimal(vip ? "300" : "100"))
                        .status(unavailable.contains(number) ? TripSeatStatus.BOOKED : TripSeatStatus.AVAILABLE)
                        .build());
            }
        }
        return seats;
    }

    private static List<String> numbers(List<TripSeatResponse> seats) {
        return seats.stream().map(TripSeatResponse::getSeatNumber).toList();
    }

    @Test
    void prefersCheapestSameSidePairOverAisleCrossing() {
        var result = SeatSuggestionEngine.suggest(grid(Set.of("B1", "B4")), 2, null, 1);

        // B2-B3 vắt qua lối đi nên bỏ qua; C1-C2 là cặp cùng phía đầu tiên
        assertThat(numbers(result)).containsExactly("C1", "C2");
    }

    @Test
    void fallsBackToAisleCrossingBlockWhenNoSameSideBlockFits() {
        var result = SeatSuggestionEngine.suggest(grid(Set.of()), 3, SeatType.STANDARD, 1);

        assertThat(numbers(result)).containsExactly("B1", "B2", "B3");
    }

    @Test
    void fallsBackToClosestClusterWhenNoContiguousRowBlockExists() {
        // Chỉ còn ghế lẻ: B1, B3, C1 → không có cặp liền kề trong cùng hàng
        Set<String> booked = new java.util.HashSet<>();
        for (TripSeatResponse s : grid(Set.of())) {
            booked.add(s.getSeatNumber());
        }
        booked.removeAll(Set.of("B1", "B3", "C1"));

        var result = SeatSuggestionEngine.suggest(grid(booked), 2, null, 1);

        assertThat(numbers(result)).containsExactly("B1", "B3");
    }

    @Test
    void respectsSeatTypeFilterAndReturnsEmptyWhenNotEnoughSeats() {
        assertThat(numbers(SeatSuggestionEngine.suggest(grid(Set.of("A1")), 2, SeatType.VIP, 1)))
                .containsExactly("A3", "A4");
        assertThat(SeatSuggestionEngine.suggest(grid(Set.of("A1")), 4, SeatType.VIP, 1)).isEmpty();
        assertThat(SeatSuggestionEngine.suggest(grid(Set.of()), 0, null, 1)).isEmpty();
    }
}
