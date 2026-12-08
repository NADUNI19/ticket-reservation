
package com.example.ticket_reservation.config;

import com.example.ticket_reservation.model.AppUser;
import com.example.ticket_reservation.model.Event;
import com.example.ticket_reservation.model.Role;
import com.example.ticket_reservation.repository.UserRepository;
import com.example.ticket_reservation.repository.EventRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Component
public class DataLoader implements CommandLineRunner {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;

    private final BCryptPasswordEncoder encoder =
            new BCryptPasswordEncoder();

    public DataLoader(
            UserRepository userRepository,
            EventRepository eventRepository) {

        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
    }

    @Override
    public void run(String... args) {

        System.out.println("Starting DataLoader...");

        if (userRepository.findByUsername("admin").isEmpty()) {

            AppUser admin = new AppUser();

            admin.setUsername("admin");
            admin.setPassword(encoder.encode("admin123"));
            admin.setFullName("System Admin");
            admin.setRole(Role.ADMIN);

            userRepository.save(admin);

            System.out.println("Admin account created!");
        }

        if (userRepository.findByUsername("organizer").isEmpty()) {

            AppUser organizer = new AppUser();

            organizer.setUsername("organizer");
            organizer.setPassword(encoder.encode("organizer123"));
            organizer.setFullName("Event Organizer");
            organizer.setRole(Role.ORGANIZER);

            userRepository.save(organizer);

            System.out.println("Organizer account created!");
        }

        if (userRepository.findByUsername("customer").isEmpty()) {

            AppUser customer = new AppUser();

            customer.setUsername("customer");
            customer.setPassword(encoder.encode("customer123"));
            customer.setFullName("Test Customer");
            customer.setRole(Role.CUSTOMER);

            userRepository.save(customer);

            System.out.println("Customer account created!");
        }

        if (eventRepository.count() == 0) {

            AppUser organizer = userRepository
                    .findByUsername("organizer")
                    .orElseThrow();

            Event event = new Event();

            event.setName("Music Concert");
            event.setVenue("Colombo");

            event.setDate(
                LocalDateTime.of(2030, 12, 31, 18, 0)
            );

            event.setTotalSeats(100);
            event.setAvailableSeats(100);

            event.setTicketPrice(
                BigDecimal.valueOf(1000.00)
            );

            event.setOrganizerId(organizer.getId());
            event.setOrganizerUsername(organizer.getUsername());

            eventRepository.save(event);

            System.out.println("Sample event created!");
        }

        System.out.println("--------------------------------");
        System.out.println("DATA LOADER COMPLETED");
        System.out.println("Total Users: " + userRepository.count());
        System.out.println("Total Events: " + eventRepository.count());
        System.out.println("--------------------------------");
    }
}
