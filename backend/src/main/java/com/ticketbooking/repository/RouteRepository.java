package com.ticketbooking.repository;

import com.ticketbooking.model.Route;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RouteRepository extends JpaRepository<Route, Long> {

    List<Route> findByOriginIgnoreCaseAndDestinationIgnoreCase(String origin, String destination);

    Optional<Route> findFirstByOriginIgnoreCaseAndDestinationIgnoreCase(String origin, String destination);

    List<Route> findByOriginContainingIgnoreCase(String origin);

    List<Route> findByDestinationContainingIgnoreCase(String destination);
}
