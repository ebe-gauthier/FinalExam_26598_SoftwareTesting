package com.campus.events.controller;

import com.campus.events.dto.Requests.PromoRequest;
import com.campus.events.model.PromoCode;
import com.campus.events.model.Role;
import com.campus.events.model.User;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.PromoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/promos")
@Auth({Role.ORGANIZER, Role.ADMIN})
@RequiredArgsConstructor
public class PromoController {
    private final PromoService promos;

    @PostMapping
    public ResponseEntity<PromoCode> create(@Valid @RequestBody PromoRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(promos.create(r, user));
    }

    @GetMapping
    public List<PromoCode> mine(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return promos.mine(user); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        promos.deactivate(id, user);
        return ResponseEntity.noContent().build();
    }
}
