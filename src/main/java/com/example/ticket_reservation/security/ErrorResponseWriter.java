
package com.example.ticket_reservation.security;

import java.io.IOException;
import java.time.LocalDateTime;

import tools.jackson.databind.ObjectMapper;

import com.example.ticket_reservation.dto.ErrorResponse;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
public class ErrorResponseWriter {

    private final ObjectMapper objectMapper;

    public ErrorResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void write(
            HttpServletResponse response,
            int status,
            String error,
            String message,
            String path) throws IOException {

        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ErrorResponse body = new ErrorResponse(
            LocalDateTime.now(),
            status,
            error,
            message,
            path,
            null
        );

        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
