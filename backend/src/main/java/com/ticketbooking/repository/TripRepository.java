package com.ticketbooking.repository;

import com.ticketbooking.model.Trip;
import com.ticketbooking.model.enums.TripStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TripRepository extends JpaRepository<Trip, Long> {

    @Query("SELECT t FROM Trip t JOIN t.route r " +
           "WHERE (:origin IS NULL OR LOWER(r.origin) LIKE LOWER(CONCAT('%',:origin,'%'))) " +
           "AND (:destination IS NULL OR LOWER(r.destination) LIKE LOWER(CONCAT('%',:destination,'%'))) " +
           "AND (:fromDate IS NULL OR t.departureTime >= :fromDate) " +
           "AND (:toDate IS NULL OR t.departureTime <= :toDate) " +
           "AND (:status IS NULL OR t.status = :status) " +
           "AND (:vehicleType IS NULL OR t.vehicle.type = :vehicleType)")
    List<Trip> searchTrips(
            @Param("origin") String origin,
            @Param("destination") String destination,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("status") TripStatus status,
            @Param("vehicleType") com.ticketbooking.model.enums.VehicleType vehicleType
    );

    List<Trip> findByStatus(TripStatus status);
}
