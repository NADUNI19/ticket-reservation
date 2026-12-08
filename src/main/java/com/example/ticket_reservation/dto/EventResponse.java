
package com.example.ticket_reservation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventResponse(
    String id,
    String name,
    String venue,
    LocalDateTime date,
    int totalSeats,
    int availableSeats,
    BigDecimal ticketPrice,
    String organizerUsername
) {}
