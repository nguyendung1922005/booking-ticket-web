package com.ticketbooking.service.impl;

import com.ticketbooking.dto.request.TripRequest;
import com.ticketbooking.dto.request.TripSearchRequest;
import com.ticketbooking.dto.response.TripResponse;
import com.ticketbooking.dto.response.TripSearchOptionsResponse;
import com.ticketbooking.dto.response.TripSearchPageResponse;
import com.ticketbooking.exception.BadRequestException;
import com.ticketbooking.exception.ConflictException;
import com.ticketbooking.exception.ResourceNotFoundException;
import com.ticketbooking.model.Route;
import com.ticketbooking.model.Seat;
import com.ticketbooking.model.Trip;
import com.ticketbooking.model.TripSeat;
import com.ticketbooking.model.Vehicle;
import com.ticketbooking.model.enums.SeatType;
import com.ticketbooking.model.enums.TripSeatStatus;
import com.ticketbooking.model.enums.TripStatus;
import com.ticketbooking.model.enums.VehicleType;
import com.ticketbooking.repository.BookingRepository;
import com.ticketbooking.repository.RouteRepository;
import com.ticketbooking.repository.SeatRepository;
import com.ticketbooking.repository.TripRepository;
import com.ticketbooking.repository.TripSeatRepository;
import com.ticketbooking.repository.VehicleRepository;
import com.ticketbooking.service.TripService;
import com.ticketbooking.util.SearchTextUtil;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TripServiceImpl implements TripService {

    private static final Set<String> VALID_TIME_SLOTS = Set.of(
            "EARLY_MORNING", "MORNING", "AFTERNOON", "EVENING"
    );
    private static final Set<String> VALID_SORT_FIELDS = Set.of(
            "departuretime", "arrivaltime", "price", "duration", "availableseats"
    );
    private static final int DEFAULT_PAGE_SIZE = 8;
    private static final int MAX_PAGE_SIZE = 50;
    /** Số ngày trước/sau ngày đã chọn dùng để gợi ý lịch giá. */
    private static final int NEARBY_DATE_RADIUS = 3;

    private final TripRepository tripRepository;
    private final TripSeatRepository tripSeatRepository;
    private final RouteRepository routeRepository;
    private final VehicleRepository vehicleRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TripResponse> searchTrips(TripSearchRequest request) {
        return evaluateSearch(request).matchedTrips();
    }

    @Override
    @Transactional(readOnly = true)
    public TripSearchPageResponse searchTripsPaged(TripSearchRequest request) {
        TripSearchRequest req = request != null ? request : new TripSearchRequest();
        SearchEvaluation evaluation = evaluateSearch(req);
        List<TripResponse> allMatched = evaluation.matchedTrips();

        int page = req.getPage() != null ? req.getPage() : 0;
        int size = req.getSize() != null ? req.getSize() : DEFAULT_PAGE_SIZE;
        if (page < 0) {
            throw new BadRequestException("Số trang không được nhỏ hơn 0");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Kích thước trang phải từ 1 đến " + MAX_PAGE_SIZE);
        }

        long totalElements = allMatched.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        int fromIndex = Math.min(page * size, allMatched.size());
        int toIndex = Math.min(fromIndex + size, allMatched.size());
        List<TripResponse> pageContent = allMatched.subList(fromIndex, toIndex);

        return TripSearchPageResponse.builder()
                .content(pageContent)
                .page(page)
                .size(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .hasNext(page + 1 < totalPages)
                .hasPrevious(page > 0)
                .facets(buildFacets(allMatched))
                .nearbyDates(buildNearbyDates(req))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TripSearchOptionsResponse getSearchOptions() {
        LocalDateTime now = LocalDateTime.now();
        List<Trip> scheduledTrips = tripRepository.findByStatus(TripStatus.SCHEDULED).stream()
                .filter(t -> t.getDepartureTime() != null && !t.getDepartureTime().isBefore(now))
                .collect(Collectors.toList());
        List<Route> allRoutes = routeRepository.findAll();
        List<Vehicle> allVehicles = vehicleRepository.findAll();

        Set<String> origins = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> destinations = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        for (Route r : allRoutes) {
            origins.add(r.getOrigin());
            destinations.add(r.getDestination());
        }
        for (Trip t : scheduledTrips) {
            origins.add(t.getRoute().getOrigin());
            destinations.add(t.getRoute().getDestination());
        }

        Map<Long, List<Trip>> tripsByRoute = scheduledTrips.stream()
                .collect(Collectors.groupingBy(t -> t.getRoute().getId()));

        List<TripSearchOptionsResponse.PopularRouteOption> popularRoutes = tripsByRoute.values().stream()
                .map(group -> {
                    Route route = group.get(0).getRoute();
                    BigDecimal minRoutePrice = group.stream()
                            .map(Trip::getBasePrice)
                            .min(Comparator.naturalOrder())
                            .orElse(BigDecimal.ZERO);
                    List<VehicleType> vehicleTypes = group.stream()
                            .map(t -> t.getVehicle().getType())
                            .distinct()
                            .sorted()
                            .collect(Collectors.toList());
                    return TripSearchOptionsResponse.PopularRouteOption.builder()
                            .origin(route.getOrigin())
                            .destination(route.getDestination())
                            .durationMinutes(route.getDurationMinutes())
                            .tripCount(group.size())
                            .minPrice(minRoutePrice)
                            .vehicleTypes(vehicleTypes)
                            .build();
                })
                .sorted(Comparator.comparingLong(TripSearchOptionsResponse.PopularRouteOption::getTripCount).reversed()
                        .thenComparing(TripSearchOptionsResponse.PopularRouteOption::getMinPrice))
                .collect(Collectors.toList());

        List<TripSearchOptionsResponse.VehicleOption> vehicleOptions = allVehicles.stream()
                .sorted(Comparator.comparing(Vehicle::getType).thenComparing(Vehicle::getName))
                .map(v -> TripSearchOptionsResponse.VehicleOption.builder()
                        .id(v.getId())
                        .name(v.getName())
                        .code(v.getCode())
                        .type(v.getType())
                        .totalSeats(v.getTotalSeats())
                        .build())
                .collect(Collectors.toList());

        BigDecimal minPrice = scheduledTrips.stream()
                .map(Trip::getBasePrice)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        BigDecimal maxPrice = scheduledTrips.stream()
                .map(Trip::getBasePrice)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        Integer minDuration = scheduledTrips.stream()
                .map(t -> t.getRoute().getDurationMinutes())
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(0);
        Integer maxDuration = scheduledTrips.stream()
                .map(t -> t.getRoute().getDurationMinutes())
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(0);

        return TripSearchOptionsResponse.builder()
                .origins(new ArrayList<>(origins))
                .destinations(new ArrayList<>(destinations))
                .popularRoutes(popularRoutes)
                .vehicles(vehicleOptions)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .minDurationMinutes(minDuration)
                .maxDurationMinutes(maxDuration)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TripResponse getTripById(Long id) {
        Trip trip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));
        return toResponsesBatch(List.of(trip)).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TripResponse> getAllTrips() {
        return tripRepository.findAll().stream()
                .sorted(Comparator.comparing(Trip::getDepartureTime, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Trip::getId, Comparator.reverseOrder()))
                .collect(Collectors.collectingAndThen(Collectors.toList(), this::toResponsesBatch));
    }

    @Override
    @Transactional
    public TripResponse createTrip(TripRequest request) {
        if (request == null) {
            throw new BadRequestException("Thông tin chuyến đi không được để trống");
        }
        Long routeId = request.resolveRouteId();
        Long vehicleId = request.resolveVehicleId();
        if (routeId == null) {
            throw new BadRequestException("Vui lòng chọn tuyến đường");
        }
        if (vehicleId == null) {
            throw new BadRequestException("Vui lòng chọn phương tiện");
        }
        if (request.getDepartureTime() == null) {
            throw new BadRequestException("Thời gian khởi hành không được để trống");
        }
        if (request.getBasePrice() == null || request.getBasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Giá vé cơ bản phải lớn hơn hoặc bằng 0");
        }

        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tuyến đường"));
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phương tiện"));

        LocalDateTime departure = request.getDepartureTime();
        LocalDateTime arrival = request.getArrivalTime() != null
                ? request.getArrivalTime()
                : departure.plusMinutes(route.getDurationMinutes());
        if (!arrival.isAfter(departure)) {
            throw new BadRequestException("Thời gian đến phải sau thời gian khởi hành");
        }

        Trip trip = Trip.builder()
                .route(route)
                .vehicle(vehicle)
                .departureTime(departure)
                .arrivalTime(arrival)
                .basePrice(request.getBasePrice())
                .status(request.getStatus() != null ? request.getStatus() : TripStatus.SCHEDULED)
                .build();

        Trip saved = tripRepository.save(trip);
        generateTripSeats(saved, vehicle);
        Trip reloaded = tripRepository.findById(saved.getId()).orElse(saved);
        return toResponsesBatch(List.of(reloaded)).get(0);
    }

    @Override
    @Transactional
    public TripResponse updateTrip(Long id, TripRequest request) {
        if (request == null) {
            throw new BadRequestException("Thông tin cập nhật chuyến đi không được để trống");
        }
        Trip trip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));

        Long newRouteId = request.resolveRouteId();
        if (newRouteId != null && !newRouteId.equals(trip.getRoute().getId())) {
            Route route = routeRepository.findById(newRouteId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tuyến đường"));
            trip.setRoute(route);
        }

        Long newVehicleId = request.resolveVehicleId();
        boolean vehicleChanged = newVehicleId != null && !newVehicleId.equals(trip.getVehicle().getId());
        if (vehicleChanged) {
            if (bookingRepository.existsByTripId(id)
                    || tripSeatRepository.existsByTripIdAndStatusNot(id, TripSeatStatus.AVAILABLE)) {
                throw new ConflictException("Không thể đổi phương tiện vì chuyến đi đã có đơn đặt vé hoặc ghế đang giữ/đã đặt");
            }
            Vehicle newVehicle = vehicleRepository.findById(newVehicleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phương tiện"));
            tripSeatRepository.deleteByTripId(id);
            tripSeatRepository.flush();
            trip.setVehicle(newVehicle);
        }

        LocalDateTime departure = request.getDepartureTime() != null ? request.getDepartureTime() : trip.getDepartureTime();
        LocalDateTime arrival = request.getArrivalTime() != null ? request.getArrivalTime() : trip.getArrivalTime();
        if (request.getDepartureTime() != null && request.getArrivalTime() == null) {
            arrival = departure.plusMinutes(trip.getRoute().getDurationMinutes());
        }
        if (!arrival.isAfter(departure)) {
            throw new BadRequestException("Thời gian đến phải sau thời gian khởi hành");
        }
        trip.setDepartureTime(departure);
        trip.setArrivalTime(arrival);

        boolean priceChanged = false;
        if (request.getBasePrice() != null) {
            if (request.getBasePrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new BadRequestException("Giá vé cơ bản phải lớn hơn hoặc bằng 0");
            }
            priceChanged = trip.getBasePrice().compareTo(request.getBasePrice()) != 0;
            trip.setBasePrice(request.getBasePrice());
        }
        if (request.getStatus() != null) {
            trip.setStatus(request.getStatus());
        }

        Trip saved = tripRepository.save(trip);
        if (vehicleChanged) {
            generateTripSeats(saved, saved.getVehicle());
        } else if (priceChanged && saved.getStatus() == TripStatus.SCHEDULED) {
            syncModifiableTripSeatPrices(saved);
        }

        Trip reloaded = tripRepository.findById(saved.getId()).orElse(saved);
        return toResponsesBatch(List.of(reloaded)).get(0);
    }

    @Override
    @Transactional
    public void deleteTrip(Long id) {
        Trip trip = tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuyến đi"));
        if (bookingRepository.existsByTripId(id)) {
            throw new ConflictException("Không thể xóa chuyến đi đã có đơn đặt vé. Hãy chuyển trạng thái sang CANCELLED.");
        }
        if (tripSeatRepository.existsByTripIdAndStatusNot(id, TripSeatStatus.AVAILABLE)) {
            throw new ConflictException("Chuyến đi đang có ghế được giữ hoặc đã đặt, không thể xóa");
        }
        tripRepository.delete(trip);
    }

    private void generateTripSeats(Trip trip, Vehicle vehicle) {
        List<Seat> vehicleSeats = seatRepository.findByVehicleIdOrderByRowIndexAscColIndexAsc(vehicle.getId());
        if (vehicleSeats.isEmpty()) {
            return;
        }
        List<TripSeat> generated = vehicleSeats.stream()
                .map(seat -> {
                    BigDecimal extra = seat.getExtraPrice() != null ? seat.getExtraPrice() : BigDecimal.ZERO;
                    return TripSeat.builder()
                            .trip(trip)
                            .seat(seat)
                            .status(TripSeatStatus.AVAILABLE)
                            .finalPrice(trip.getBasePrice().add(extra))
                            .build();
                })
                .collect(Collectors.toList());
        tripSeatRepository.saveAll(generated);
    }

    private void syncModifiableTripSeatPrices(Trip trip) {
        LocalDateTime now = LocalDateTime.now();
        List<TripSeat> tripSeats = tripSeatRepository.findByTripId(trip.getId());
        List<TripSeat> updatedSeats = new ArrayList<>();
        for (TripSeat ts : tripSeats) {
            if (ts.getStatus() == TripSeatStatus.BOOKED) {
                continue;
            }
            boolean activeHold = ts.getStatus() == TripSeatStatus.HOLDING
                    && ts.getLockedUntil() != null
                    && !ts.getLockedUntil().isBefore(now);
            if (!activeHold) {
                BigDecimal extra = ts.getSeat().getExtraPrice() != null ? ts.getSeat().getExtraPrice() : BigDecimal.ZERO;
                ts.setFinalPrice(trip.getBasePrice().add(extra));
                updatedSeats.add(ts);
            }
        }
        if (!updatedSeats.isEmpty()) {
            tripSeatRepository.saveAll(updatedSeats);
        }
    }

    private SearchEvaluation evaluateSearch(TripSearchRequest rawRequest) {
        TripSearchRequest req = rawRequest != null ? rawRequest : new TripSearchRequest();
        validateSearchRequest(req);

        LocalDate startDate = req.getDepartureDateFrom() != null ? req.getDepartureDateFrom() : req.getDepartureDate();
        LocalDate endDate = req.getDepartureDateTo() != null ? req.getDepartureDateTo() : req.getDepartureDate();
        LocalDateTime fromDateTime = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime toDateTime = endDate != null ? endDate.atTime(23, 59, 59) : null;

        TripStatus targetStatus = resolveTargetStatus(req);
        Set<String> timeSlots = normalizeTimeSlots(req.getDepartureTimeSlots());

        // Mặc định (chỉ tìm chuyến SCHEDULED) thì ẩn các chuyến đã qua giờ khởi hành.
        LocalDateTime notDepartedBefore = shouldHideDepartedTrips(req) ? LocalDateTime.now() : null;

        Specification<Trip> spec = buildSpecification(req, fromDateTime, toDateTime, targetStatus, notDepartedBefore);
        List<Trip> dbCandidates = tripRepository.findAll(spec);

        String normOrigin = SearchTextUtil.normalize(req.getOrigin());
        String normDestination = SearchTextUtil.normalize(req.getDestination());
        String normKeyword = SearchTextUtil.normalize(req.getKeyword());

        List<Trip> textAndSlotFiltered = dbCandidates.stream()
                .filter(t -> SearchTextUtil.matchesLocation(t.getRoute().getOrigin(), normOrigin))
                .filter(t -> SearchTextUtil.matchesLocation(t.getRoute().getDestination(), normDestination))
                .filter(t -> matchesKeyword(t, normKeyword))
                .filter(t -> matchesTimeSlots(t.getDepartureTime(), timeSlots))
                .collect(Collectors.toList());

        List<TripResponse> enriched = toResponsesBatch(textAndSlotFiltered);

        Integer minSeats = req.getMinAvailableSeats();
        SeatType seatType = req.getSeatType();

        List<TripResponse> seatFiltered = enriched.stream()
                .filter(resp -> matchesSeatRequirements(resp, minSeats, seatType))
                .sorted(buildComparator(req.getSortBy(), req.getSortDir()))
                .collect(Collectors.toList());

        return new SearchEvaluation(seatFiltered);
    }

    private void validateSearchRequest(TripSearchRequest req) {
        if (req.getMinPrice() != null && req.getMinPrice() < 0) {
            throw new BadRequestException("Giá tối thiểu không được âm");
        }
        if (req.getMaxPrice() != null && req.getMaxPrice() < 0) {
            throw new BadRequestException("Giá tối đa không được âm");
        }
        if (req.getMinPrice() != null && req.getMaxPrice() != null && req.getMinPrice() > req.getMaxPrice()) {
            throw new BadRequestException("Giá tối thiểu không được lớn hơn giá tối đa");
        }

        LocalDate startDate = req.getDepartureDateFrom() != null ? req.getDepartureDateFrom() : req.getDepartureDate();
        LocalDate endDate = req.getDepartureDateTo() != null ? req.getDepartureDateTo() : req.getDepartureDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("Ngày khởi hành bắt đầu không được sau ngày kết thúc");
        }

        if (req.getMinAvailableSeats() != null && req.getMinAvailableSeats() < 1) {
            throw new BadRequestException("Số ghế trống tối thiểu phải từ 1 trở lên");
        }
        if (req.getMaxDurationMinutes() != null && req.getMaxDurationMinutes() < 1) {
            throw new BadRequestException("Thời gian di chuyển tối đa phải lớn hơn 0 phút");
        }

        if (req.getDepartureTimeSlots() != null) {
            for (String slot : req.getDepartureTimeSlots()) {
                if (slot != null && !slot.isBlank()) {
                    String upper = slot.trim().toUpperCase(Locale.ROOT);
                    if (!VALID_TIME_SLOTS.contains(upper)) {
                        throw new BadRequestException("Khung giờ khởi hành không hợp lệ: " + slot);
                    }
                }
            }
        }

        if (req.getSortBy() != null && !req.getSortBy().isBlank()) {
            String s = req.getSortBy().trim().toLowerCase(Locale.ROOT);
            if (!VALID_SORT_FIELDS.contains(s)) {
                throw new BadRequestException("Tiêu chí sắp xếp không hợp lệ: " + req.getSortBy());
            }
        }
        if (req.getSortDir() != null && !req.getSortDir().isBlank()) {
            String d = req.getSortDir().trim().toLowerCase(Locale.ROOT);
            if (!Set.of("asc", "desc").contains(d)) {
                throw new BadRequestException("Hướng sắp xếp không hợp lệ: " + req.getSortDir());
            }
        }
    }

    private boolean shouldHideDepartedTrips(TripSearchRequest req) {
        return req.getStatus() == null && !Boolean.TRUE.equals(req.getIncludeAllStatuses());
    }

    private TripStatus resolveTargetStatus(TripSearchRequest req) {
        if (req.getStatus() != null) {
            return req.getStatus();
        }
        if (Boolean.TRUE.equals(req.getIncludeAllStatuses())) {
            return null;
        }
        return TripStatus.SCHEDULED;
    }

    private Specification<Trip> buildSpecification(
            TripSearchRequest req,
            LocalDateTime fromDateTime,
            LocalDateTime toDateTime,
            TripStatus targetStatus,
            LocalDateTime notDepartedBefore
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<Trip, Route> routeJoin = root.join("route");
            Join<Trip, Vehicle> vehicleJoin = root.join("vehicle");

            if (targetStatus != null) {
                predicates.add(cb.equal(root.get("status"), targetStatus));
            }
            if (req.getVehicleType() != null) {
                predicates.add(cb.equal(vehicleJoin.get("type"), req.getVehicleType()));
            }
            if (req.getVehicleCode() != null && !req.getVehicleCode().isBlank()) {
                predicates.add(cb.equal(cb.upper(vehicleJoin.get("code")),
                        req.getVehicleCode().trim().toUpperCase(Locale.ROOT)));
            }
            if (notDepartedBefore != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("departureTime"), notDepartedBefore));
            }
            if (fromDateTime != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("departureTime"), fromDateTime));
            }
            if (toDateTime != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("departureTime"), toDateTime));
            }
            if (req.getMinPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("basePrice"), BigDecimal.valueOf(req.getMinPrice())));
            }
            if (req.getMaxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("basePrice"), BigDecimal.valueOf(req.getMaxPrice())));
            }
            if (req.getMaxDurationMinutes() != null) {
                predicates.add(cb.lessThanOrEqualTo(routeJoin.get("durationMinutes"), req.getMaxDurationMinutes()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Set<String> normalizeTimeSlots(List<String> rawSlots) {
        if (rawSlots == null || rawSlots.isEmpty()) {
            return Set.of();
        }
        return rawSlots.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    private boolean matchesTimeSlots(LocalDateTime departureTime, Set<String> timeSlots) {
        if (timeSlots.isEmpty()) {
            return true;
        }
        return timeSlots.contains(resolveTimeSlot(departureTime));
    }

    private String resolveTimeSlot(LocalDateTime departureTime) {
        int hour = departureTime.getHour();
        if (hour < 6) return "EARLY_MORNING";
        if (hour < 12) return "MORNING";
        if (hour < 18) return "AFTERNOON";
        return "EVENING";
    }

    private boolean matchesKeyword(Trip trip, String normalizedKeyword) {
        if (normalizedKeyword.isEmpty()) {
            return true;
        }
        String combined = String.join(" ",
                trip.getVehicle().getName(),
                trip.getVehicle().getCode(),
                trip.getRoute().getOrigin(),
                trip.getRoute().getDestination()
        );
        return SearchTextUtil.matchesAllTokens(combined, normalizedKeyword);
    }

    private boolean matchesSeatRequirements(TripResponse resp, Integer minSeats, SeatType seatType) {
        if (seatType != null) {
            int requiredForType = minSeats != null ? minSeats : 1;
            int availableForType = seatType == SeatType.VIP
                    ? resp.getAvailableVipSeats()
                    : resp.getAvailableStandardSeats();
            return availableForType >= requiredForType;
        }
        if (minSeats != null) {
            return resp.getAvailableSeats() >= minSeats;
        }
        return true;
    }

    private Comparator<TripResponse> buildComparator(String sortBy, String sortDir) {
        String field = sortBy == null || sortBy.isBlank() ? "departureTime" : sortBy.trim().toLowerCase(Locale.ROOT);
        boolean desc = sortDir != null && sortDir.trim().equalsIgnoreCase("desc");

        Comparator<TripResponse> comparator = switch (field) {
            case "arrivaltime" -> Comparator.comparing(TripResponse::getArrivalTime, Comparator.nullsLast(Comparator.naturalOrder()));
            case "price" -> Comparator.comparing(TripResponse::getBasePrice, Comparator.nullsLast(Comparator.naturalOrder()));
            case "duration" -> Comparator.comparing(TripResponse::getDurationMinutes, Comparator.nullsLast(Comparator.naturalOrder()));
            case "availableseats" -> Comparator.comparingInt(TripResponse::getAvailableSeats);
            default -> Comparator.comparing(TripResponse::getDepartureTime, Comparator.nullsLast(Comparator.naturalOrder()));
        };

        comparator = desc ? comparator.reversed() : comparator;
        return comparator.thenComparing(TripResponse::getDepartureTime).thenComparing(TripResponse::getId);
    }

    private TripSearchPageResponse.SearchFacets buildFacets(List<TripResponse> trips) {
        BigDecimal minPrice = trips.stream()
                .map(TripResponse::getBasePrice)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        BigDecimal maxPrice = trips.stream()
                .map(TripResponse::getBasePrice)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        long flightCount = trips.stream().filter(t -> t.getVehicleType() == VehicleType.FLIGHT).count();
        long busCount = trips.stream().filter(t -> t.getVehicleType() == VehicleType.BUS).count();

        Map<String, Long> timeSlotCounts = new LinkedHashMap<>();
        timeSlotCounts.put("EARLY_MORNING", 0L);
        timeSlotCounts.put("MORNING", 0L);
        timeSlotCounts.put("AFTERNOON", 0L);
        timeSlotCounts.put("EVENING", 0L);
        for (TripResponse trip : trips) {
            if (trip.getDepartureTime() != null) {
                String slot = resolveTimeSlot(trip.getDepartureTime());
                timeSlotCounts.computeIfPresent(slot, (k, v) -> v + 1);
            }
        }

        return TripSearchPageResponse.SearchFacets.builder()
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .flightCount(flightCount)
                .busCount(busCount)
                .timeSlotCounts(timeSlotCounts)
                .build();
    }

    /**
     * Lịch giá các ngày lân cận: chỉ tính khi người dùng tìm đúng một ngày khởi hành.
     * Giữ nguyên các bộ lọc khác, chỉ nới khoảng ngày ra ±NEARBY_DATE_RADIUS ngày
     * (không lùi về trước hôm nay).
     */
    private List<TripSearchPageResponse.DateSuggestion> buildNearbyDates(TripSearchRequest req) {
        LocalDate startDate = req.getDepartureDateFrom() != null ? req.getDepartureDateFrom() : req.getDepartureDate();
        LocalDate endDate = req.getDepartureDateTo() != null ? req.getDepartureDateTo() : req.getDepartureDate();
        if (startDate == null || !startDate.equals(endDate)) {
            return List.of();
        }

        LocalDate today = LocalDate.now();
        LocalDate windowStart = startDate.minusDays(NEARBY_DATE_RADIUS);
        if (windowStart.isBefore(today)) {
            windowStart = today;
        }
        LocalDate windowEnd = startDate.plusDays(NEARBY_DATE_RADIUS);
        if (windowEnd.isBefore(windowStart)) {
            return List.of();
        }

        TripSearchRequest windowReq = req.toBuilder()
                .departureDate(null)
                .departureDateFrom(windowStart)
                .departureDateTo(windowEnd)
                .build();
        Map<LocalDate, List<TripResponse>> byDate = evaluateSearch(windowReq).matchedTrips().stream()
                .collect(Collectors.groupingBy(t -> t.getDepartureTime().toLocalDate()));

        List<TripSearchPageResponse.DateSuggestion> suggestions = new ArrayList<>();
        for (LocalDate d = windowStart; !d.isAfter(windowEnd); d = d.plusDays(1)) {
            List<TripResponse> trips = byDate.getOrDefault(d, List.of());
            BigDecimal minPrice = trips.stream()
                    .map(TripResponse::getBasePrice)
                    .filter(Objects::nonNull)
                    .min(Comparator.naturalOrder())
                    .orElse(null);
            suggestions.add(TripSearchPageResponse.DateSuggestion.builder()
                    .date(d)
                    .tripCount(trips.size())
                    .minPrice(minPrice)
                    .selected(d.equals(startDate))
                    .build());
        }
        return suggestions;
    }

    private List<TripResponse> toResponsesBatch(List<Trip> trips) {
        if (trips == null || trips.isEmpty()) {
            return List.of();
        }
        List<Long> tripIds = trips.stream().map(Trip::getId).collect(Collectors.toList());
        Map<Long, TripSeatRepository.TripSeatSummaryProjection> summaryMap =
                tripSeatRepository.summarizeAvailableByTripIds(tripIds, LocalDateTime.now())
                        .stream()
                        .collect(Collectors.toMap(
                                TripSeatRepository.TripSeatSummaryProjection::getTripId,
                                Function.identity()
                        ));

        return trips.stream()
                .map(t -> toResponse(t, summaryMap.get(t.getId())))
                .collect(Collectors.toList());
    }

    private TripResponse toResponse(Trip t, TripSeatRepository.TripSeatSummaryProjection summary) {
        int available = summary != null && summary.getTotalAvailable() != null
                ? summary.getTotalAvailable().intValue() : 0;
        int availableStd = summary != null && summary.getAvailableStandard() != null
                ? summary.getAvailableStandard().intValue() : 0;
        int availableVip = summary != null && summary.getAvailableVip() != null
                ? summary.getAvailableVip().intValue() : 0;
        BigDecimal minSeatPrice = summary != null && summary.getMinAvailablePrice() != null
                ? summary.getMinAvailablePrice() : t.getBasePrice();
        BigDecimal maxSeatPrice = summary != null && summary.getMaxAvailablePrice() != null
                ? summary.getMaxAvailablePrice() : t.getBasePrice();

        return TripResponse.builder()
                .id(t.getId())
                .origin(t.getRoute().getOrigin())
                .destination(t.getRoute().getDestination())
                .durationMinutes(t.getRoute().getDurationMinutes())
                .departureTime(t.getDepartureTime())
                .arrivalTime(t.getArrivalTime())
                .basePrice(t.getBasePrice())
                .status(t.getStatus())
                .vehicleType(t.getVehicle().getType())
                .vehicleName(t.getVehicle().getName())
                .vehicleCode(t.getVehicle().getCode())
                .vehicleId(t.getVehicle().getId())
                .routeId(t.getRoute().getId())
                .availableSeats(available)
                .availableStandardSeats(availableStd)
                .availableVipSeats(availableVip)
                .minSeatPrice(minSeatPrice)
                .maxSeatPrice(maxSeatPrice)
                .totalSeats(t.getVehicle().getTotalSeats())
                .build();
    }

    private record SearchEvaluation(List<TripResponse> matchedTrips) {
    }
}
