package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.RouteRequest;
import com.ticketbooking.dto.response.RouteResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Route;
import com.ticketbooking.repository.RouteRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.service.RouteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RouteServiceImpl implements RouteService {

    private final RouteRepository routeRepository;
    private final TripRepository tripRepository;

    @Override
    @Transactional(readOnly = true)
    public List<RouteResponse> getAllRoutes() {
        return routeRepository.findAll().stream()
                .sorted(Comparator.comparing(Route::getId))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public RouteResponse getRouteById(Long id) {
        Route route = routeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tuyến đường"));
        return toResponse(route);
    }

    @Override
    @Transactional
    public RouteResponse createRoute(RouteRequest request) {
        String origin = request.getOrigin().trim();
        String destination = request.getDestination().trim();
        if (origin.equalsIgnoreCase(destination)) {
            throw new BadRequestException("Điểm đi và điểm đến không được trùng nhau");
        }
        if (routeRepository.existsByOriginIgnoreCaseAndDestinationIgnoreCase(origin, destination)) {
            throw new ConflictException("Tuyến đường " + origin + " → " + destination + " đã tồn tại");
        }

        Route route = Route.builder()
                .origin(origin)
                .destination(destination)
                .durationMinutes(request.getDurationMinutes())
                .build();
        return toResponse(routeRepository.save(route));
    }

    @Override
    @Transactional
    public RouteResponse updateRoute(Long id, RouteRequest request) {
        Route route = routeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tuyến đường"));
        String origin = request.getOrigin().trim();
        String destination = request.getDestination().trim();
        if (origin.equalsIgnoreCase(destination)) {
            throw new BadRequestException("Điểm đi và điểm đến không được trùng nhau");
        }
        routeRepository.findFirstByOriginIgnoreCaseAndDestinationIgnoreCase(origin, destination)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException("Tuyến đường " + origin + " → " + destination + " đã tồn tại");
                });

        route.setOrigin(origin);
        route.setDestination(destination);
        route.setDurationMinutes(request.getDurationMinutes());
        return toResponse(routeRepository.save(route));
    }

    @Override
    @Transactional
    public void deleteRoute(Long id) {
        if (!routeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy tuyến đường");
        }
        if (tripRepository.existsByRouteId(id)) {
            throw new ConflictException("Không thể xóa tuyến đường đang được sử dụng bởi chuyến đi");
        }
        routeRepository.deleteById(id);
    }

    private RouteResponse toResponse(Route route) {
        return RouteResponse.builder()
                .id(route.getId())
                .origin(route.getOrigin())
                .destination(route.getDestination())
                .durationMinutes(route.getDurationMinutes())
                .tripCount(tripRepository.countByRouteId(route.getId()))
                .build();
    }
}
