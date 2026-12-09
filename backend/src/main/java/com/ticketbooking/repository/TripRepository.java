package com.ticketbooking.repository;

import com.ticketbooking.model.Trip;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TripRepository extends JpaRepository<Trip, Long>, JpaSpecificationExecutor<Trip> {

    @Override
    @EntityGraph(attributePaths = {"route", "vehicle"})
    @NonNull
    List<Trip> findAll(@Nullable Specification<Trip> spec);

    @Override
    @EntityGraph(attributePaths = {"route", "vehicle"})
    @NonNull
    List<Trip> findAll();

    @Override
    @EntityGraph(attributePaths = {"route", "vehicle"})
    @NonNull
    Optional<Trip> findById(@NonNull Long id);

    @EntityGraph(attributePaths = {"route", "vehicle"})
    List<Trip> findByStatus(TripStatus status);

    boolean existsByRouteId(Long routeId);

    boolean existsByVehicleId(Long vehicleId);

    long countByRouteId(Long routeId);

    long countByVehicleId(Long vehicleId);

    @Query("SELECT t FROM Trip t JOIN FETCH t.route r JOIN FETCH t.vehicle v " +
           "WHERE (:origin IS NULL OR LOWER(r.origin) LIKE LOWER(CONCAT('%',:origin,'%'))) " +
           "AND (:destination IS NULL OR LOWER(r.destination) LIKE LOWER(CONCAT('%',:destination,'%'))) " +
           "AND (:fromDate IS NULL OR t.departureTime >= :fromDate) " +
           "AND (:toDate IS NULL OR t.departureTime <= :toDate) " +
           "AND (:status IS NULL OR t.status = :status) " +
           "AND (:vehicleType IS NULL OR v.type = :vehicleType)")
    List<Trip> searchTrips(
            @Param("origin") String origin,
            @Param("destination") String destination,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("status") TripStatus status,
            @Param("vehicleType") VehicleType vehicleType
    );
}
