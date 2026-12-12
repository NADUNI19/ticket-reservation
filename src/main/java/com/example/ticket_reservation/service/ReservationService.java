
package com.example.ticket_reservation.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.example.ticket_reservation.dto.ReservationRequest;
import com.example.ticket_reservation.dto.ReservationUpdateRequest;
import com.example.ticket_reservation.dto.ReservationResponse;
import com.example.ticket_reservation.exception.ApiException;
import com.example.ticket_reservation.model.*;
import com.example.ticket_reservation.repository.*;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final EventService eventService;
    private final MongoTemplate mongoTemplate;

    public ReservationService(
            ReservationRepository reservationRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            EventService eventService,
            MongoTemplate mongoTemplate) {

        this.reservationRepository = reservationRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.eventService = eventService;
        this.mongoTemplate = mongoTemplate;
    }

    // CREATE RESERVATION - CUSTOMER
    public ReservationResponse book(
            ReservationRequest request,
            String username) {

        AppUser customer = getUser(username);

        Event event = eventRepository.findById(request.eventId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "Event not found"
            ));

        if (customer.getRole() != Role.CUSTOMER) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Only customers can book tickets"
            );
        }

        if (!event.getDate().isAfter(LocalDateTime.now())) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "This event has already started"
            );
        }

        if (request.seats() < 1 || request.seats() > 10) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "Seats must be between 1 and 10"
            );
        }

        boolean seatsTaken = eventService.takeSeats(
            event.getId(),
            request.seats()
        );

        if (!seatsTaken) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Not enough available seats"
            );
        }

        try {

            Reservation reservation = new Reservation();

            reservation.setCode("RES-" + UUID.randomUUID());

            reservation.setCustomerId(customer.getId());
            reservation.setCustomerUsername(customer.getUsername());

            reservation.setEventId(event.getId());
            reservation.setEventName(event.getName());

            reservation.setSeats(request.seats());

            BigDecimal amount = event.getTicketPrice()
                .multiply(BigDecimal.valueOf(request.seats()));

            reservation.setAmount(amount);

            reservation.setStatus(ReservationStatus.CONFIRMED);
            reservation.setCreatedAt(LocalDateTime.now());

            return toResponse(
                reservationRepository.save(reservation)
            );

        } catch (RuntimeException ex) {

            eventService.releaseSeats(
                event.getId(),
                request.seats()
            );

            throw ex;
        }
    }


    // CUSTOMER - GET OWN RESERVATIONS
    public List<ReservationResponse> myReservations(
            String username) {

        AppUser customer = getUser(username);

        if (customer.getRole() != Role.CUSTOMER) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Only customers can access their reservations"
            );
        }

        return reservationRepository
            .findByCustomerId(customer.getId())
            .stream()
            .map(this::toResponse)
            .toList();
    }


    // ADMIN - GET ALL RESERVATIONS
    // ORGANIZER - GET OWN EVENT RESERVATIONS
    public List<ReservationResponse> staffReservations(
            String username) {

        AppUser user = getUser(username);

        if (user.getRole() == Role.ADMIN) {

            // Admin can see all reservations
            return reservationRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
        }

        if (user.getRole() == Role.ORGANIZER) {

            // Find events created by this organizer
            return eventRepository.findAll()
                .stream()
                .filter(event ->
                    user.getId().equals(event.getOrganizerId())
                )
                .flatMap(event ->
                    reservationRepository
                        .findByEventId(event.getId())
                        .stream()
                )
                .map(this::toResponse)
                .toList();
        }

        throw new ApiException(
            HttpStatus.FORBIDDEN,
            "You are not allowed to view staff reservations"
        );
    }


    // CUSTOMER - UPDATE OWN RESERVATION
    public ReservationResponse update(
            String reservationId,
            ReservationUpdateRequest request,
            String username) {

        AppUser customer = getUser(username);

        if (customer.getRole() != Role.CUSTOMER) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Only customers can update reservations"
            );
        }

        int newSeats = request.getSeats();

        if (newSeats < 1 || newSeats > 10) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "Seats must be between 1 and 10"
            );
        }

        Reservation reservation =
            reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ApiException(
                    HttpStatus.NOT_FOUND,
                    "Reservation not found"
                ));

        // Check ownership
        if (!customer.getId().equals(reservation.getCustomerId())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "You can only update your own reservation"
            );
        }

        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Only confirmed reservations can be updated"
            );
        }

        int oldSeats = reservation.getSeats();

        if (oldSeats == newSeats) {
            return toResponse(reservation);
        }

        Event event = eventRepository.findById(reservation.getEventId())
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "Event not found"
            ));

        if (!event.getDate().isAfter(LocalDateTime.now())) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "This event has already started"
            );
        }

        int difference = newSeats - oldSeats;

        // Take additional seats if increasing
        if (difference > 0) {

            boolean seatsTaken = eventService.takeSeats(
                event.getId(),
                difference
            );

            if (!seatsTaken) {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Not enough available seats"
                );
            }
        }

        Query query = new Query(
            Criteria.where("_id").is(reservationId)
                .and("customerId").is(customer.getId())
                .and("status").is(ReservationStatus.CONFIRMED)
                .and("seats").is(oldSeats)
        );

        BigDecimal newAmount = event.getTicketPrice()
            .multiply(BigDecimal.valueOf(newSeats));

        Update update = new Update()
            .set("seats", newSeats)
            .set("amount", newAmount);

        Reservation updated;

        try {

            updated = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                Reservation.class
            );

        } catch (RuntimeException ex) {

            if (difference > 0) {
                eventService.releaseSeats(
                    event.getId(),
                    difference
                );
            }

            throw ex;
        }

        if (updated == null) {

            if (difference > 0) {
                eventService.releaseSeats(
                    event.getId(),
                    difference
                );
            }

            throw new ApiException(
                HttpStatus.CONFLICT,
                "Reservation was changed. Please try again"
            );
        }

        // Release extra seats if decreasing
        if (difference < 0) {
            eventService.releaseSeats(
                event.getId(),
                Math.abs(difference)
            );
        }

        return toResponse(updated);
    }


    // CUSTOMER - CANCEL OWN RESERVATION
    // ADMIN - CANCEL ANY RESERVATION
    public ReservationResponse cancelForRole(
            String reservationId,
            String username) {

        AppUser user = getUser(username);

        Query query = new Query(
            Criteria.where("_id").is(reservationId)
                .and("status").is(ReservationStatus.CONFIRMED)
        );

        if (user.getRole() == Role.CUSTOMER) {

            query.addCriteria(
                Criteria.where("customerId").is(user.getId())
            );

        } else if (user.getRole() != Role.ADMIN) {

            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "You are not allowed to cancel this reservation"
            );
        }

        Update update = new Update()
            .set("status", ReservationStatus.CANCELLED);

        Reservation cancelled = mongoTemplate.findAndModify(
            query,
            update,
            FindAndModifyOptions.options().returnNew(true),
            Reservation.class
        );

        if (cancelled == null) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Reservation not found, not allowed, or already cancelled"
            );
        }

        // Release seats after cancellation
        eventService.releaseSeats(
            cancelled.getEventId(),
            cancelled.getSeats()
        );

        return toResponse(cancelled);
    }


    // GET USER
    private AppUser getUser(String username) {

        return userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));
    }


    // CONVERT TO RESPONSE DTO
    private ReservationResponse toResponse(
            Reservation reservation) {

        return new ReservationResponse(
            reservation.getId(),
            reservation.getCode(),
            reservation.getEventId(),
            reservation.getEventName(),
            reservation.getSeats(),
            reservation.getAmount(),
            reservation.getStatus(),
            reservation.getCreatedAt()
        );
    }
}
