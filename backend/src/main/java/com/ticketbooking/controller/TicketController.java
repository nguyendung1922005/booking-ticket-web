package com.ticketbooking.controller;

import com.ticketbooking.dto.response.ApiResponse;
import com.ticketbooking.dto.response.TicketResponse;
import com.ticketbooking.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayInputStream;
import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Endpoints for viewing and exporting/printing tickets")
public class TicketController {

    private final TicketService ticketService;

    @GetMapping("/{id}")
    @Operation(summary = "Get ticket by ID", description = "Retrieve ticket details by ticket ID")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicketById(@PathVariable Long id) {
        TicketResponse ticket = ticketService.getTicketById(id);
        return ResponseEntity.ok(ApiResponse.success(ticket));
    }

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "Get tickets by booking", description = "Retrieve all tickets associated with a booking ID")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> getTicketsByBookingId(@PathVariable Long bookingId) {
        List<TicketResponse> tickets = ticketService.getTicketsByBookingId(bookingId);
        return ResponseEntity.ok(ApiResponse.success(tickets));
    }

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Export ticket as PDF", description = "Download or print electronic ticket boarding pass in PDF format")
    public ResponseEntity<InputStreamResource> downloadTicketPdf(@PathVariable Long id) {
        ByteArrayInputStream bis = ticketService.generateTicketPdf(id);

        HttpHeaders headers = new HttpHeaders();
        headers.add("Content-Disposition", "inline; filename=ticket_" + id + ".pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(bis));
    }
}
