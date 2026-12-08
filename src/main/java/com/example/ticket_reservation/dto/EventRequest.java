
package com.example.ticket_reservation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EventRequest(

    @NotBlank(message = "Event name is required")
    String name,

    @NotBlank(message = "Venue is required")
    String venue,

    @NotNull
    @Future(message = "Event date must be in the future")
    LocalDateTime date,

    @Min(1)
    int totalSeats,

    @NotNull
    @DecimalMin(value = "0.0")
    BigDecimal ticketPrice

) {}
