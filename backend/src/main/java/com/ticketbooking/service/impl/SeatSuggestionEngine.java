package com.ticketbooking.service.impl;

import com.ticketbooking.dto.response.TripSeatResponse;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Thuật toán gợi ý ghế cho nhóm hành khách, không phụ thuộc Spring/JPA để dễ kiểm thử.
 *
 * Thứ tự ưu tiên:
 * 1. N ghế liền nhau trong cùng một hàng, cùng một phía lối đi.
 * 2. N ghế liền nhau trong cùng một hàng nhưng vắt qua lối đi.
 * 3. N ghế gần nhau nhất (theo khoảng cách hàng/cột) khi không còn dãy liền kề.
 * Trong cùng một mức: tổng giá thấp hơn, rồi hàng gần đầu xe/máy bay hơn, rồi cột nhỏ hơn.
 */
final class SeatSuggestionEngine {

    private static final int ROW_DISTANCE_WEIGHT = 3;

    private SeatSuggestionEngine() {
    }

    static List<TripSeatResponse> suggest(List<TripSeatResponse> seats, int count, SeatType seatType, int aisleAfterCol) {
        if (seats == null || count <= 0) {
            return List.of();
        }
        List<TripSeatResponse> candidates = seats.stream()
                .filter(s -> s.getStatus() == TripSeatStatus.AVAILABLE)
                .filter(s -> s.getRowIndex() != null && s.getColIndex() != null)
                .filter(s -> seatType == null || s.getSeatType() == seatType)
                .sorted(Comparator.comparingInt(TripSeatResponse::getRowIndex)
                        .thenComparingInt(TripSeatResponse::getColIndex))
                .toList();
        if (candidates.size() < count) {
            return List.of();
        }

        List<TripSeatResponse> sameSide = bestContiguousBlock(candidates, count, aisleAfterCol, false);
        if (!sameSide.isEmpty()) {
            return sameSide;
        }
        List<TripSeatResponse> acrossAisle = bestContiguousBlock(candidates, count, aisleAfterCol, true);
        if (!acrossAisle.isEmpty()) {
            return acrossAisle;
        }
        return bestCluster(candidates, count);
    }

    private static List<TripSeatResponse> bestContiguousBlock(
            List<TripSeatResponse> candidates, int count, int aisleAfterCol, boolean allowCrossAisle) {
        Map<Integer, Map<Integer, TripSeatResponse>> byRow = new TreeMap<>();
        for (TripSeatResponse s : candidates) {
            byRow.computeIfAbsent(s.getRowIndex(), r -> new HashMap<>()).put(s.getColIndex(), s);
        }

        List<TripSeatResponse> best = List.of();
        BigDecimal bestPrice = null;
        for (Map<Integer, TripSeatResponse> rowSeats : byRow.values()) {
            int maxCol = rowSeats.keySet().stream().max(Integer::compareTo).orElse(-1);
            for (int start = 0; start + count - 1 <= maxCol; start++) {
                List<TripSeatResponse> window = new ArrayList<>(count);
                for (int c = start; c < start + count; c++) {
                    TripSeatResponse seat = rowSeats.get(c);
                    if (seat == null) {
                        break;
                    }
                    window.add(seat);
                }
                if (window.size() != count) {
                    continue;
                }
                boolean crossesAisle = aisleAfterCol >= 0 && start <= aisleAfterCol && start + count - 1 > aisleAfterCol;
                if (crossesAisle && !allowCrossAisle) {
                    continue;
                }
                BigDecimal price = totalPrice(window);
                // Duyệt theo hàng rồi cột tăng dần nên chỉ cần thay khi rẻ hơn hẳn.
                if (bestPrice == null || price.compareTo(bestPrice) < 0) {
                    best = window;
                    bestPrice = price;
                }
            }
        }
        return best;
    }

    private static List<TripSeatResponse> bestCluster(List<TripSeatResponse> candidates, int count) {
        List<TripSeatResponse> best = List.of();
        long bestSpread = Long.MAX_VALUE;
        BigDecimal bestPrice = null;
        for (TripSeatResponse anchor : candidates) {
            List<TripSeatResponse> cluster = candidates.stream()
                    .sorted(Comparator.comparingInt((TripSeatResponse s) -> distance(anchor, s))
                            .thenComparingInt(TripSeatResponse::getRowIndex)
                            .thenComparingInt(TripSeatResponse::getColIndex))
                    .limit(count)
                    .toList();
            long spread = cluster.stream().mapToLong(s -> distance(anchor, s)).sum();
            BigDecimal price = totalPrice(cluster);
            if (spread < bestSpread || (spread == bestSpread && price.compareTo(bestPrice) < 0)) {
                best = cluster;
                bestSpread = spread;
                bestPrice = price;
            }
        }
        return best.stream()
                .sorted(Comparator.comparingInt(TripSeatResponse::getRowIndex)
                        .thenComparingInt(TripSeatResponse::getColIndex))
                .toList();
    }

    private static int distance(TripSeatResponse a, TripSeatResponse b) {
        return Math.abs(a.getRowIndex() - b.getRowIndex()) * ROW_DISTANCE_WEIGHT
                + Math.abs(a.getColIndex() - b.getColIndex());
    }

    private static BigDecimal totalPrice(List<TripSeatResponse> seats) {
        return seats.stream()
                .map(TripSeatResponse::getFinalPrice)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
