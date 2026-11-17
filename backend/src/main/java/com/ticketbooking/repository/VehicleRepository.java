package com.ticketbooking.repository;

import com.ticketbooking.model.Vehicle;
import com.ticketbooking.model.enums.TripType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    Optional<Vehicle> findByCode(String code);

    List<Vehicle> findByType(TripType type);

    Boolean existsByCode(String code);
}
