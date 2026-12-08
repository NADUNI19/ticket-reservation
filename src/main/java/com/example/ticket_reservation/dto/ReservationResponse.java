
package com.example.ticket_reservation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.ticket_reservation.model.ReservationStatus;

public record ReservationResponse(
    String id,
    String code,
    String eventId,
    String eventName,
    int seats,
    BigDecimal amount,
    ReservationStatus status,
    LocalDateTime createdAt
) {}
