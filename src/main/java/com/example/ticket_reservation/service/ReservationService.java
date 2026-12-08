
package com.example.ticket_reservation.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.example.ticket_reservation.dto.ReservationRequest;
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

    public ReservationResponse book(
            ReservationRequest request,
            String username) {

        AppUser customer = userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "Customer not found"
            ));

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

            reservation.setCode(
                "RES-" + UUID.randomUUID()
            );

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

    public List<ReservationResponse> myReservations(
            String username) {

        AppUser customer = getUser(username);

        return reservationRepository
            .findByCustomerId(customer.getId())
            .stream()
            .map(this::toResponse)
            .toList();
    }

    public ReservationResponse cancel(
            String reservationId,
            String username) {

        AppUser customer = getUser(username);

        Query query = new Query(
            Criteria.where("_id").is(reservationId)
                .and("customerId").is(customer.getId())
                .and("status").is(ReservationStatus.CONFIRMED)
        );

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
                "Reservation not found, not owned by you, or already cancelled"
            );
        }

        eventService.releaseSeats(
            cancelled.getEventId(),
            cancelled.getSeats()
        );

        return toResponse(cancelled);
    }

    private AppUser getUser(String username) {

        return userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));
    }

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
