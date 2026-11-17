package com.ticketbooking.repository;

import com.ticketbooking.model.Trip;
import com.ticketbooking.model.enums.TripType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {

    Optional<Trip> findByTripNumber(String tripNumber);

    List<Trip> findByTripType(TripType tripType);

    List<Trip> findByRouteId(Long routeId);

    List<Trip> findByVehicleId(Long vehicleId);

    @Query("SELECT t FROM Trip t " +
           "WHERE (:origin IS NULL OR LOWER(t.route.origin) LIKE LOWER(CONCAT('%', :origin, '%'))) " +
           "AND (:destination IS NULL OR LOWER(t.route.destination) LIKE LOWER(CONCAT('%', :destination, '%'))) " +
           "AND (:tripType IS NULL OR t.tripType = :tripType) " +
           "AND (:startDate IS NULL OR t.departureTime >= :startDate) " +
           "AND (:endDate IS NULL OR t.departureTime <= :endDate) " +
           "ORDER BY t.departureTime ASC")
    List<Trip> searchTrips(@Param("origin") String origin,
                           @Param("destination") String destination,
                           @Param("tripType") TripType tripType,
                           @Param("startDate") LocalDateTime startDate,
                           @Param("endDate") LocalDateTime endDate);
}
