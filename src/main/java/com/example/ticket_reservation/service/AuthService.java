
package com.example.ticket_reservation.service;

import java.util.List;

import com.example.ticket_reservation.dto.*;
import com.example.ticket_reservation.exception.ApiException;
import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.repository.UserRepository;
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
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.userRepository = userRepository;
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

    private UserResponse toUserResponse(AppUser user) {

        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getFullName(),
            user.getRole()
        );
    }
}
