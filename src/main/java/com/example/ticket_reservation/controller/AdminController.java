
package com.example.ticket_reservation.controller;

import java.util.List;

import com.example.ticket_reservation.dto.StatsResponse;
import com.example.ticket_reservation.dto.UserResponse;
import com.example.ticket_reservation.service.AdminService;
import com.example.ticket_reservation.service.AuthService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final AuthService authService;

    public AdminController(
            AdminService adminService,
            AuthService authService) {

        this.adminService = adminService;
        this.authService = authService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> users() {

        return ResponseEntity.ok(
            authService.listUsers()
        );
    }

    @GetMapping("/stats")
    public ResponseEntity<StatsResponse> stats() {

        return ResponseEntity.ok(
            adminService.getStats()
        );
    }
}
