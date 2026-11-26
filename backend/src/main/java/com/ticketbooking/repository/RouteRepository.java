package com.ticketbooking.repository;

import com.ticketbooking.model.Route;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RouteRepository extends JpaRepository<Route, Long> {
    List<Route> findByOriginIgnoreCaseAndDestinationIgnoreCase(String origin, String destination);
    List<Route> findByOriginIgnoreCase(String origin);
    List<Route> findByDestinationIgnoreCase(String destination);
}
