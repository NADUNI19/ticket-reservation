
package com.example.ticket_reservation.service;

import java.util.List;

import com.example.ticket_reservation.dto.*;
import com.example.ticket_reservation.exception.ApiException;
import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.model.ReservationStatus;
import com.example.ticket_reservation.repository.UserRepository;
import com.example.ticket_reservation.repository.ReservationRepository;
import com.example.ticket_reservation.security.JwtService;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public UserResponse register(RegisterRequest request) {

        if (userRepository.existsByUsername(request.username())) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Username already exists"
            );
        }

        AppUser user = new AppUser(
            request.username(),
            passwordEncoder.encode(request.password()),
            request.fullName(),
            Role.CUSTOMER
        );

        user = userRepository.save(user);

        return toUserResponse(user);
    }

    public AuthResponse login(LoginRequest request) {

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    request.username(),
                    request.password()
                )
            );
        } catch (org.springframework.security.core.AuthenticationException ex) {
            throw new ApiException(
                HttpStatus.UNAUTHORIZED,
                "Invalid username or password"
            );
        }

        AppUser user = userRepository.findByUsername(request.username())
            .orElseThrow(() -> new ApiException(
                HttpStatus.UNAUTHORIZED,
                "Invalid username or password"
            ));

        UserDetails details = User.withUsername(user.getUsername())
            .password(user.getPassword())
            .roles(user.getRole().name())
            .build();

        String token = jwtService.generateToken(details);

        return new AuthResponse(
            token,
            "Bearer",
            jwtService.getExpiration() / 1000,
            AuthResponse.Role.valueOf(user.getRole().name()),
            toUserResponse(user)
        );
    }

    public UserResponse me(String username) {

        AppUser user = userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));

        return toUserResponse(user);
    }

    public List<UserResponse> listUsers() {

        return userRepository.findAll()
            .stream()
            .map(this::toUserResponse)
            .toList();
    }

    // ADMIN: Update user
    public UserResponse updateUser(
            String userId,
            UserUpdateRequest request) {

        AppUser user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));

        if (request.getFullName() != null
                && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName());
        }

        if (request.getRole() != null
                && !request.getRole().isBlank()) {
            try {
                user.setRole(Role.valueOf(
                    request.getRole().trim().toUpperCase()
                ));
            } catch (IllegalArgumentException ex) {
                throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid role"
                );
            }
        }

        if (request.getPassword() != null
                && !request.getPassword().isBlank()) {
            user.setPassword(
                passwordEncoder.encode(request.getPassword())
            );
        }

        return toUserResponse(userRepository.save(user));
    }

    // ADMIN: Delete user with safety checks
    public void deleteUser(
            String userId,
            String currentUsername) {

        AppUser user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));

        // Prevent admin from deleting own account
        if (user.getUsername().equals(currentUsername)) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "You cannot delete your own account"
            );
        }

        // Prevent deletion if confirmed reservations exist
        boolean hasReservations =
            reservationRepository
                .existsByCustomerUsernameAndStatus(
                    user.getUsername(),
                    ReservationStatus.CONFIRMED
                );
                

        if (hasReservations) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Cannot delete user with confirmed reservations"
            );
        }

        userRepository.delete(user);
    }

    private UserResponse toUserResponse(AppUser user) {

        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getFullName(),
            user.getRole()
        );
        
    }
    
}
