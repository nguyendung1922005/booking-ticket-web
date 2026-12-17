package com.ticketbooking.service;

import com.ticketbooking.dto.request.RouteRequest;
import com.ticketbooking.dto.response.RouteResponse;

import java.util.List;

public interface RouteService {
    List<RouteResponse> getAllRoutes();
    RouteResponse getRouteById(Long id);
    RouteResponse createRoute(RouteRequest request);
    RouteResponse updateRoute(Long id, RouteRequest request);
    void deleteRoute(Long id);
}
