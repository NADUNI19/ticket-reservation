
package com.example.ticket_reservation.service;

import java.util.List;

import com.example.ticket_reservation.dto.EventRequest;
import com.example.ticket_reservation.dto.EventResponse;
import com.example.ticket_reservation.exception.ApiException;
import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Event;
import com.example.ticket_reservation.model.ReservationStatus;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;
import com.example.ticket_reservation.repository.UserRepository;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final MongoTemplate mongoTemplate;

    public EventService(
            EventRepository eventRepository,
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            MongoTemplate mongoTemplate) {

        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public EventResponse create(EventRequest request, String username) {

        AppUser organizer = getUser(username);

        Event event = new Event();

        event.setName(request.name());
        event.setVenue(request.venue());
        event.setDate(request.date());

        event.setTotalSeats(request.totalSeats());
        event.setAvailableSeats(request.totalSeats());

        event.setTicketPrice(request.ticketPrice());

        event.setOrganizerId(organizer.getId());
        event.setOrganizerUsername(organizer.getUsername());

        return toResponse(eventRepository.save(event));
    }

    public List<EventResponse> getAll(String search) {

        List<Event> events;

        if (search == null || search.isBlank()) {
            events = eventRepository.findAll();
        } else {
            events = eventRepository
                .findByNameContainingIgnoreCase(search);
        }

        return events.stream().map(this::toResponse).toList();
    }

    public EventResponse getById(String id) {

        return toResponse(getEvent(id));
    }

    public EventResponse update(
            String id,
            EventRequest request,
            String username) {

        Event event = getEvent(id);

        AppUser user = getUser(username);

        checkOwnership(event, user);

        int soldSeats =
            event.getTotalSeats() - event.getAvailableSeats();

        if (request.totalSeats() < soldSeats) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Total seats cannot be less than sold seats"
            );
        }

        event.setName(request.name());
        event.setVenue(request.venue());
        event.setDate(request.date());
        event.setTotalSeats(request.totalSeats());
        event.setAvailableSeats(
            request.totalSeats() - soldSeats
        );
        event.setTicketPrice(request.ticketPrice());

        return toResponse(eventRepository.save(event));
    }

    public void delete(String id, String username) {

        Event event = getEvent(id);
        AppUser user = getUser(username);

        checkOwnership(event, user);

        boolean hasActiveReservations =
            !reservationRepository.findByEventIdAndStatus(
                id, ReservationStatus.CONFIRMED
            ).isEmpty();

        if (hasActiveReservations) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Cannot delete event with active reservations"
            );
        }

        eventRepository.delete(event);
    }

    public boolean takeSeats(String eventId, int seats) {

        Query query = new Query(
            Criteria.where("_id").is(eventId)
                .and("availableSeats").gte(seats)
        );

        Update update = new Update()
            .inc("availableSeats", -seats);

        Event updated = mongoTemplate.findAndModify(
            query,
            update,
            Event.class
        );

        return updated != null;
    }

    public void releaseSeats(String eventId, int seats) {

        Query query = new Query(
            Criteria.where("_id").is(eventId)
                .and("availableSeats")
                .lte(Integer.MAX_VALUE - seats)
        );

        Update update = new Update()
            .inc("availableSeats", seats);

        Event updated = mongoTemplate.findAndModify(
            query,
            update,
            Event.class
        );

        if (updated == null) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Unable to release seats"
            );
        }
    }

    private Event getEvent(String id) {

        return eventRepository.findById(id)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "Event not found"
            ));
    }

    private AppUser getUser(String username) {

        return userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));
    }

    private void checkOwnership(Event event, AppUser user) {

        if (user.getRole() != Role.ADMIN &&
                !event.getOrganizerId().equals(user.getId())) {

            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "You cannot manage another organizer's event"
            );
        }
    }

    private EventResponse toResponse(Event event) {

        return new EventResponse(
            event.getId(),
            event.getName(),
            event.getVenue(),
            event.getDate(),
            event.getTotalSeats(),
            event.getAvailableSeats(),
            event.getTicketPrice(),
            event.getOrganizerUsername()
        );
    }
}
