package com.ticketbooking.repository;

import com.ticketbooking.model.Vehicle;
import com.ticketbooking.model.enums.VehicleType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    Optional<Vehicle> findByCode(String code);
    Optional<Vehicle> findByCodeIgnoreCase(String code);
    List<Vehicle> findByType(VehicleType type);
}
