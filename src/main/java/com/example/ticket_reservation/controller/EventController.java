
package com.example.ticket_reservation.controller;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;

import com.example.ticket_reservation.dto.EventRequest;
import com.example.ticket_reservation.dto.EventResponse;
import com.example.ticket_reservation.service.EventService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public ResponseEntity<List<EventResponse>> getAll(
            @RequestParam(required = false) String search) {

        return ResponseEntity.ok(
            eventService.getAll(search)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getById(
            @PathVariable String id) {

        return ResponseEntity.ok(
            eventService.getById(id)
        );
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZER')")
    public ResponseEntity<EventResponse> create(
            @Valid @RequestBody EventRequest request,
            Principal principal) {

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(eventService.create(
                request,
                principal.getName()
            ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZER')")
    public ResponseEntity<EventResponse> update(
            @PathVariable String id,
            @Valid @RequestBody EventRequest request,
            Principal principal) {

        return ResponseEntity.ok(
            eventService.update(
                id,
                request,
                principal.getName()
            )
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZER')")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            Principal principal) {

        eventService.delete(id, principal.getName());

        return ResponseEntity.noContent().build();
    }
}
