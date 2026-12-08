
package com.example.ticket_reservation.service;

import java.math.BigDecimal;
import java.util.List;

import com.example.ticket_reservation.dto.StatsResponse;
import com.example.ticket_reservation.model.Reservation;
import com.example.ticket_reservation.model.ReservationStatus;
import com.example.ticket_reservation.repository.EventRepository;
import com.example.ticket_reservation.repository.ReservationRepository;
import com.example.ticket_reservation.repository.UserRepository;

import org.springframework.stereotype.Service;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final ReservationRepository reservationRepository;

    public AdminService(
            UserRepository userRepository,
            EventRepository eventRepository,
            ReservationRepository reservationRepository) {

        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.reservationRepository = reservationRepository;
    }

    public StatsResponse getStats() {

        long totalUsers = userRepository.count();

        long totalEvents = eventRepository.count();

        List<Reservation> confirmed =
            reservationRepository.findAll()
                .stream()
                .filter(r -> r.getStatus()
                    == ReservationStatus.CONFIRMED)
                .toList();

        long ticketsSold = confirmed.stream()
            .mapToLong(Reservation::getSeats)
            .sum();

        BigDecimal revenue = confirmed.stream()
            .map(Reservation::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new StatsResponse(
            totalUsers,
            totalEvents,
            ticketsSold,
            revenue
        );
    }
}
