
package com.example.ticket_reservation.dto;

public record AuthResponse(
    String token,
    String type,
    long expiresIn,
    Role role,
    UserResponse user
) {
    public enum Role {
        ADMIN,
        ORGANIZER,
        CUSTOMER
    }
}
