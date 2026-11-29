package com.ticketbooking.model;

import com.ticketbooking.model.enums.Role;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "users")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(name = "user_email", unique = true, nullable = false, length = 100)
    private String email;

    @Column(name = "user_password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "user_full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "user_phone", length = 15)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_role", nullable = false, length = 10)
    private Role role;

    @Builder.Default
    @Column(name = "user_is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "user_created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Booking> bookings;

    @OneToMany(mappedBy = "lockedByUser", fetch = FetchType.LAZY)
    private List<TripSeat> heldSeats;
}
