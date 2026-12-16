package com.campus.events.controller;

import com.campus.events.dto.Requests.AdminCreateUser;
import com.campus.events.model.*;
import com.campus.events.repository.EventRepository;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Admin console: users, moderation, analytics, audit log, payouts (SRS 3.1, REQ-4, REQ-29, BR-5). */
@RestController
@RequestMapping("/api/admin")
@Auth(Role.ADMIN)
@RequiredArgsConstructor
public class AdminController {
    private final UserService users;
    private final EventService events;
    private final EventRepository eventRepo;
    private final ReportService reports;
    private final AuditService audit;
    private final PayoutService payouts;

    @GetMapping("/users")
    public List<User> users() { return users.all(); }

    @PostMapping("/users")
    public ResponseEntity<User> createUser(@Valid @RequestBody AdminCreateUser r, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) {
        return ResponseEntity.status(HttpStatus.CREATED).body(users.adminCreate(r, admin));
    }

    @PostMapping("/users/{id}/suspend")
    public User suspend(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) { return users.setStatus(id, admin, true); }

    @PostMapping("/users/{id}/activate")
    public User activate(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) { return users.setStatus(id, admin, false); }

    @PostMapping("/users/{id}/verify-organizer")
    public User verifyOrganizer(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) { return users.verifyOrganizer(id, admin); }

    @PostMapping("/users/{id}/role")
    public User role(@PathVariable String id, @RequestBody Map<String, String> body, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) {
        return users.changeRole(id, Role.valueOf(body.get("role").toUpperCase()), admin);
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) {
        users.delete(id, admin);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/events")
    public List<Event> allEvents() { return eventRepo.findAll(); }

    @PostMapping("/events/{id}/suspend")
    public Event suspendEvent(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) { return events.suspend(id, admin, true); }

    @PostMapping("/events/{id}/unsuspend")
    public Event unsuspendEvent(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User admin) { return events.suspend(id, admin, false); }

    @GetMapping("/analytics")
    public Map<String, Object> analytics() { return reports.platform(); }

    @GetMapping("/audit-logs")
    public List<AuditLog> auditLogs() { return audit.recent(); }

    @PostMapping("/payouts/run")
    public List<Payout> runPayouts(@RequestAttribute(AuthInterceptor.USER_ATTR) User admin) { return payouts.run(admin); }
}
