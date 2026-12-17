package com.ticketbooking.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Table(name = "routes")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Route {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "route_id")
    private Long id;

    @Column(name = "route_origin", nullable = false, length = 100)
    private String origin;

    @Column(name = "route_destination", nullable = false, length = 100)
    private String destination;

    @Column(name = "route_duration_minutes", nullable = false)
    private Integer durationMinutes;

    @OneToMany(mappedBy = "route", fetch = FetchType.LAZY)
    private List<Trip> trips;
}
