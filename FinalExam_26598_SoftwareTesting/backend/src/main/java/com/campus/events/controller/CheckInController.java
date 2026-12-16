package com.campus.events.controller;

import com.campus.events.dto.Requests.*;
import com.campus.events.model.Role;
import com.campus.events.model.User;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.CheckInService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/checkin")
@Auth({Role.STAFF, Role.ORGANIZER, Role.ADMIN})
@RequiredArgsConstructor
public class CheckInController {
    private final CheckInService checkIn;

    @PostMapping("/scan")
    public CheckInService.ScanResult scan(@Valid @RequestBody ScanRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return checkIn.scan(user, r);
    }

    @PostMapping("/manual")
    public Map<String, Object> manual(@Valid @RequestBody ManualCheckIn r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return checkIn.manual(user, r);
    }

    @GetMapping("/manifest/{eventId}")
    public List<Map<String, Object>> manifest(@PathVariable String eventId, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return checkIn.manifest(user, eventId);
    }

    @PostMapping("/sync")
    public List<Map<String, Object>> sync(@Valid @RequestBody SyncRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return checkIn.sync(user, r);
    }
}
