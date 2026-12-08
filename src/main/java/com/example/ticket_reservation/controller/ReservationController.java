
package com.example.ticket_reservation.controller;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;

import com.example.ticket_reservation.dto.ReservationRequest;
import com.example.ticket_reservation.dto.ReservationResponse;
import com.example.ticket_reservation.service.ReservationService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reservations")
@PreAuthorize("hasRole('CUSTOMER')")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(
            ReservationService reservationService) {

        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> book(
            @Valid @RequestBody ReservationRequest request,
            Principal principal) {

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(reservationService.book(
                request,
                principal.getName()
            ));
    }

   @GetMapping("/my")
    public ResponseEntity<List<ReservationResponse>> myReservations(
            Principal principal) {

        return ResponseEntity.ok(
            reservationService.myReservations(
                principal.getName()
            )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ReservationResponse> cancel(
            @PathVariable String id,
            Principal principal) {

        return ResponseEntity.ok(
            reservationService.cancel(
                id,
                principal.getName()
            )
        );
    }
}
