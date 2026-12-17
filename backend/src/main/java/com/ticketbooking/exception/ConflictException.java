package com.ticketbooking.exception;

import lombok.Getter;

import java.util.List;

@Getter
public class ConflictException extends RuntimeException {

    private final List<Long> conflictingTripSeatIds;
    private final List<String> conflictingSeatNumbers;

    public ConflictException(String message) {
        super(message);
        this.conflictingTripSeatIds = List.of();
        this.conflictingSeatNumbers = List.of();
    }

    public ConflictException(String message, List<Long> conflictingTripSeatIds, List<String> conflictingSeatNumbers) {
        super(message);
        this.conflictingTripSeatIds = conflictingTripSeatIds != null ? conflictingTripSeatIds : List.of();
        this.conflictingSeatNumbers = conflictingSeatNumbers != null ? conflictingSeatNumbers : List.of();
    }
}
