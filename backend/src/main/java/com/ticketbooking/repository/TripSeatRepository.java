package com.ticketbooking.repository;

import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.TripSeatStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TripSeatRepository extends JpaRepository<TripSeat, Long> {

    interface TripSeatSummaryProjection {
        Long getTripId();
        Long getTotalAvailable();
        Long getAvailableStandard();
        Long getAvailableVip();
        BigDecimal getMinAvailablePrice();
        BigDecimal getMaxAvailablePrice();
    }

    @EntityGraph(attributePaths = {"seat", "lockedByUser"})
    List<TripSeat> findByTripId(Long tripId);

    List<TripSeat> findByTripIdAndStatus(Long tripId, TripSeatStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT ts FROM TripSeat ts WHERE ts.id = :id")
    Optional<TripSeat> findByIdWithLock(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT ts FROM TripSeat ts JOIN FETCH ts.seat JOIN FETCH ts.trip WHERE ts.id IN :ids ORDER BY ts.id ASC")
    List<TripSeat> findAllByIdsWithLockOrderByIdAsc(@Param("ids") List<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT ts FROM TripSeat ts JOIN FETCH ts.seat JOIN FETCH ts.trip WHERE ts.trip.id = :tripId AND ts.seat.id IN :seatIds ORDER BY ts.id ASC")
    List<TripSeat> findAllByTripAndSeatIdsWithLockOrderByIdAsc(@Param("tripId") Long tripId, @Param("seatIds") List<Long> seatIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("SELECT ts FROM TripSeat ts WHERE ts.trip.id = :tripId AND ts.lockedByUser.id = :userId AND ts.status = :status ORDER BY ts.id ASC")
    List<TripSeat> findByTripIdAndLockedByUserIdAndStatusForUpdate(
            @Param("tripId") Long tripId,
            @Param("userId") Long userId,
            @Param("status") TripSeatStatus status
    );

    @Query("""
        SELECT COUNT(ts) FROM TripSeat ts
        WHERE ts.trip.id = :tripId
          AND ts.lockedByUser.id = :userId
          AND ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING
          AND (ts.lockedUntil IS NULL OR ts.lockedUntil >= :now)
          AND ts.id NOT IN :excludedIds
    """)
    long countActiveHoldsByUserOnTripExcluding(
            @Param("tripId") Long tripId,
            @Param("userId") Long userId,
            @Param("now") LocalDateTime now,
            @Param("excludedIds") List<Long> excludedIds
    );

    @Query("SELECT ts FROM TripSeat ts WHERE ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING AND ts.lockedUntil < :now")
    List<TripSeat> findExpiredHolds(@Param("now") LocalDateTime now);

    @Query("SELECT ts.id FROM TripSeat ts WHERE ts.trip.id = :tripId AND ts.seat.id IN :seatIds ORDER BY ts.id ASC")
    List<Long> findIdsByTripAndSeatIds(@Param("tripId") Long tripId, @Param("seatIds") List<Long> seatIds);

    @Modifying
    @Query("""
        UPDATE TripSeat ts
        SET ts.status = com.ticketbooking.model.enums.TripSeatStatus.AVAILABLE,
            ts.lockedByUser = null,
            ts.lockedUntil = null
        WHERE ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING
          AND ts.lockedUntil < :now
          AND NOT EXISTS (
              SELECT 1 FROM Ticket t
              WHERE t.tripSeat = ts
                AND t.status = com.ticketbooking.model.enums.TicketStatus.ACTIVE
                AND t.booking.status IN (
                    com.ticketbooking.model.enums.BookingStatus.PAID,
                    com.ticketbooking.model.enums.BookingStatus.PROCESSING
                )
          )
    """)
    int releaseExpiredHolds(@Param("now") LocalDateTime now);

    @Query("SELECT ts FROM TripSeat ts JOIN FETCH ts.seat JOIN FETCH ts.trip WHERE ts.id IN :ids")
    List<TripSeat> findAllByIds(@Param("ids") List<Long> ids);

    @Query("SELECT ts FROM TripSeat ts JOIN FETCH ts.trip WHERE ts.seat.id = :seatId AND ts.status <> com.ticketbooking.model.enums.TripSeatStatus.BOOKED")
    List<TripSeat> findModifiableBySeatId(@Param("seatId") Long seatId);

    @Query("""
        SELECT ts.trip.id AS tripId,
               SUM(CASE WHEN (ts.status = com.ticketbooking.model.enums.TripSeatStatus.AVAILABLE
                              OR (ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING AND ts.lockedUntil < :now))
                        THEN 1L ELSE 0L END) AS totalAvailable,
               SUM(CASE WHEN (ts.status = com.ticketbooking.model.enums.TripSeatStatus.AVAILABLE
                              OR (ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING AND ts.lockedUntil < :now))
                             AND ts.seat.seatType = com.ticketbooking.model.enums.SeatType.STANDARD
                        THEN 1L ELSE 0L END) AS availableStandard,
               SUM(CASE WHEN (ts.status = com.ticketbooking.model.enums.TripSeatStatus.AVAILABLE
                              OR (ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING AND ts.lockedUntil < :now))
                             AND ts.seat.seatType = com.ticketbooking.model.enums.SeatType.VIP
                        THEN 1L ELSE 0L END) AS availableVip,
               MIN(CASE WHEN (ts.status = com.ticketbooking.model.enums.TripSeatStatus.AVAILABLE
                              OR (ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING AND ts.lockedUntil < :now))
                        THEN ts.finalPrice ELSE NULL END) AS minAvailablePrice,
               MAX(CASE WHEN (ts.status = com.ticketbooking.model.enums.TripSeatStatus.AVAILABLE
                              OR (ts.status = com.ticketbooking.model.enums.TripSeatStatus.HOLDING AND ts.lockedUntil < :now))
                        THEN ts.finalPrice ELSE NULL END) AS maxAvailablePrice
        FROM TripSeat ts
        WHERE ts.trip.id IN :tripIds
        GROUP BY ts.trip.id
    """)
    List<TripSeatSummaryProjection> summarizeAvailableByTripIds(
            @Param("tripIds") List<Long> tripIds,
            @Param("now") LocalDateTime now
    );
}
