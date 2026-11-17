package com.ticketbooking.repository;

import com.ticketbooking.model.Seat;
import com.ticketbooking.model.enums.SeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByVehicleId(Long vehicleId);

    List<Seat> findByVehicleIdAndStatus(Long vehicleId, SeatStatus status);

    Optional<Seat> findByVehicleIdAndSeatNumber(Long vehicleId, String seatNumber);

    @Query("SELECT s FROM Seat s WHERE s.vehicle.id = :vehicleId AND s.id NOT IN (" +
           "SELECT t.seat.id FROM Ticket t WHERE t.booking.trip.id = :tripId AND t.booking.status != 'CANCELLED')")
    List<Seat> findAvailableSeatsForTrip(@Param("vehicleId") Long vehicleId, @Param("tripId") Long tripId);
}
