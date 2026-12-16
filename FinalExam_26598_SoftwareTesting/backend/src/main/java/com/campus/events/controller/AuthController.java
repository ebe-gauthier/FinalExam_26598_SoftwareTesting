package com.campus.events.controller;

import com.campus.events.dto.Requests.*;
import com.campus.events.model.User;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody Register r, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.register(r, req.getRemoteAddr()));
    }

    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody Login l, HttpServletRequest req) {
        return auth.login(l, req.getRemoteAddr());
    }

    @PostMapping("/social")
    public Map<String, Object> social(@Valid @RequestBody Social s, HttpServletRequest req) {
        return auth.social(s, req.getRemoteAddr());
    }

    @GetMapping("/verify-email")
    public Map<String, Object> verifyEmail(@RequestParam String token) { return auth.verifyEmail(token); }

    @PostMapping("/verify-otp")
    public Map<String, Object> verifyOtp(@Valid @RequestBody Otp o) { return auth.verifyOtp(o); }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgot(@Valid @RequestBody Forgot f) { return auth.forgot(f); }

    @PostMapping("/reset-password")
    public Map<String, Object> reset(@Valid @RequestBody Reset r) { return auth.reset(r); }

    @Auth
    @GetMapping("/me")
    public User me(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return user; }
}
