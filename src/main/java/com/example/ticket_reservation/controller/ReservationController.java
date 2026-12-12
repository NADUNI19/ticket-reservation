
package com.example.ticket_reservation.controller;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;

import com.example.ticket_reservation.dto.ReservationRequest;
import com.example.ticket_reservation.dto.ReservationResponse;
import com.example.ticket_reservation.dto.ReservationUpdateRequest;
import com.example.ticket_reservation.service.ReservationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(
            ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    // CUSTOMER - Create reservation
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ReservationResponse> book(
            @Valid @RequestBody ReservationRequest request,
            Principal principal) {

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(reservationService.book(
                request,
                principal.getName()
            ));
    }

    // CUSTOMER - Get own reservations
    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<ReservationResponse>> myReservations(
            Principal principal) {

        return ResponseEntity.ok(
            reservationService.myReservations(
                principal.getName()
            )
        );
    }

    // ADMIN / ORGANIZER - Get reservations
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ORGANIZER')")
    public ResponseEntity<List<ReservationResponse>> allReservations(
            Principal principal) {

        return ResponseEntity.ok(
            reservationService.staffReservations(
                principal.getName()
            )
        );
    }

    // CUSTOMER - Update own reservation
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ReservationResponse> update(
            @PathVariable String id,
            @Valid @RequestBody ReservationUpdateRequest request,
            Principal principal) {

        return ResponseEntity.ok(
            reservationService.update(
                id,
                request,
                principal.getName()
            )
        );
    }

    // CUSTOMER / ADMIN - Cancel reservation
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ReservationResponse> cancel(
            @PathVariable String id,
            Principal principal) {

        return ResponseEntity.ok(
            reservationService.cancelForRole(
                id,
                principal.getName()
            )
        );
    }
}
