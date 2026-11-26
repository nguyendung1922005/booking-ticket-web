package com.ticketbooking.repository;

import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.enums.TripSeatStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TripSeatRepository extends JpaRepository<TripSeat, Long> {

    List<TripSeat> findByTripId(Long tripId);

    List<TripSeat> findByTripIdAndStatus(Long tripId, TripSeatStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ts FROM TripSeat ts WHERE ts.id = :id")
    Optional<TripSeat> findByIdWithLock(@Param("id") Long id);

    @Query("SELECT ts FROM TripSeat ts WHERE ts.status = 'HOLDING' AND ts.lockedUntil < :now")
    List<TripSeat> findExpiredHolds(@Param("now") LocalDateTime now);

    @Query("SELECT ts FROM TripSeat ts WHERE ts.id IN :ids")
    List<TripSeat> findAllByIds(@Param("ids") List<Long> ids);
}
