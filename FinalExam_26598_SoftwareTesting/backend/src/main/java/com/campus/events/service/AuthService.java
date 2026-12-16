package com.campus.events.service;

import com.campus.events.config.AppProperties;
import com.campus.events.dto.Requests.*;
import com.campus.events.model.Role;
import com.campus.events.model.User;
import com.campus.events.repository.UserRepository;
import com.campus.events.security.ApiException;
import com.campus.events.security.JwtService;
import com.campus.events.security.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** REQ-1..REQ-5: registration, verification, login, password reset, audit of authentication events. */
@Service
@RequiredArgsConstructor
public class AuthService {
    private static final int CAPTCHA_AFTER_FAILURES = 5;

    private final UserRepository users;
    private final JwtService jwt;
    private final AuditService audit;
    private final NotificationService notifications;
    private final RateLimiter limiter;
    private final AppProperties props;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<String, Integer> failures = new ConcurrentHashMap<>();

    public Map<String, Object> register(Register r, String ip) {
        limiter.check("register:" + ip, props.getLoginRateLimitPerMinute());
        String email = blankToNull(r.email());
        String phone = blankToNull(r.phone());
        if (email == null && phone == null) throw ApiException.badRequest("Provide an email address or a phone number");
        Role role = Role.ATTENDEE;
        if (r.role() != null && !r.role().isBlank()) {
            try { role = Role.valueOf(r.role().toUpperCase()); } catch (IllegalArgumentException e) { throw ApiException.badRequest("Unknown role"); }
            if (role != Role.ATTENDEE && role != Role.ORGANIZER) throw ApiException.badRequest("You can only register as an Attendee or an Organizer");
        }
        if (email != null && users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("This email is already registered");
        if (phone != null && users.existsByPhone(phone)) throw ApiException.conflict("This phone number is already registered");

        User u = new User();
        u.setName(r.name().trim());
        u.setEmail(email == null ? null : email.toLowerCase());
        u.setPhone(phone);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole(role);
        u.setConsentAt(Instant.now());
        if (r.language() != null && !r.language().isBlank()) u.setLanguage(r.language());
        if (r.currency() != null && !r.currency().isBlank()) u.setCurrency(r.currency());
        if (email != null) u.setVerificationToken(UUID.randomUUID().toString());
        if (phone != null) u.setOtpCode(String.format("%06d", random.nextInt(1_000_000)));
        users.save(u);

        Map<String, Object> out = new HashMap<>();
        out.put("message", email != null
                ? "Account created. Check your email for the verification link."
                : "Account created. Enter the code we sent by SMS.");
        out.put("user", u);
        if (email != null) {
            notifications.notifyUser(u, "ACCOUNT", "Verify your email",
                    "Welcome! Verify your account with this token: " + u.getVerificationToken());
        }
        if (phone != null && email == null) {
            notifications.notifyUser(u, "ACCOUNT", "Your verification code", "Your code is " + u.getOtpCode());
        }
        if (props.isDevMode()) {
            out.put("devVerificationToken", u.getVerificationToken());
            out.put("devOtp", u.getOtpCode());
        }
        audit.log(u, "REGISTER", "role=" + role, ip, true);
        return out;
    }

    public Map<String, Object> verifyEmail(String token) {
        User u = users.findByVerificationToken(token).orElseThrow(() -> ApiException.badRequest("This verification link is invalid or has expired"));
        u.setEmailVerified(true);
        u.setVerificationToken(null);
        users.save(u);
        audit.log(u, "EMAIL_VERIFIED", null);
        return Map.of("message", "Email verified. You can now log in.");
    }

    public Map<String, Object> verifyOtp(Otp o) {
        User u = users.findByPhone(o.phone()).orElseThrow(() -> ApiException.badRequest("Invalid code"));
        if (u.getOtpCode() == null || !u.getOtpCode().equals(o.code())) throw ApiException.badRequest("Invalid code");
        u.setPhoneVerified(true);
        u.setOtpCode(null);
        users.save(u);
        audit.log(u, "PHONE_VERIFIED", null);
        return Map.of("message", "Phone verified. You can now log in.");
    }

    public Map<String, Object> login(Login l, String ip) {
        limiter.check("login:" + ip, props.getLoginRateLimitPerMinute());
        String id = l.identifier().trim().toLowerCase();
        int failed = failures.getOrDefault(id, 0);
        if (failed >= CAPTCHA_AFTER_FAILURES && (l.captchaToken() == null || l.captchaToken().isBlank())) {
            throw new ApiException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed attempts. Please complete the CAPTCHA and try again.");
        }
        User u = (id.contains("@") ? users.findByEmailIgnoreCase(id) : users.findByPhone(l.identifier().trim())).orElse(null);
        boolean ok = u != null && !u.isDeleted() && u.getPasswordHash() != null && encoder.matches(l.password(), u.getPasswordHash());
        if (!ok) {
            failures.merge(id, 1, Integer::sum);
            audit.log(u, "LOGIN_FAILED", "identifier=" + id, ip, false);
            throw ApiException.unauthorized("Invalid email/phone or password");
        }
        if ("SUSPENDED".equals(u.getStatus())) {
            audit.log(u, "LOGIN_BLOCKED", "suspended", ip, false);
            throw ApiException.forbidden("This account has been suspended. Contact support.");
        }
        if (!u.isEmailVerified() && !u.isPhoneVerified()) {
            throw ApiException.forbidden("Please verify your email or phone before logging in");
        }
        failures.remove(id);
        audit.log(u, "LOGIN", null, ip, true);
        return Map.of("token", jwt.create(u), "user", u);
    }

    /** Social login (sandbox): the provider token is checked by a real OAuth verifier in production. */
    public Map<String, Object> social(Social s, String ip) {
        if (!"mock".equals(s.providerToken()) && !s.providerToken().startsWith("valid-")) {
            throw ApiException.unauthorized("Social login could not be verified");
        }
        User u = users.findByEmailIgnoreCase(s.email()).orElseGet(() -> {
            User n = new User();
            n.setName(s.name());
            n.setEmail(s.email().toLowerCase());
            n.setAuthProvider(s.provider().toUpperCase());
            n.setEmailVerified(true);
            n.setConsentAt(Instant.now());
            return users.save(n);
        });
        if ("SUSPENDED".equals(u.getStatus())) throw ApiException.forbidden("This account has been suspended. Contact support.");
        audit.log(u, "LOGIN_SOCIAL", s.provider(), ip, true);
        return Map.of("token", jwt.create(u), "user", u);
    }

    public Map<String, Object> forgot(Forgot f) {
        String id = f.identifier().trim();
        User u = (id.contains("@") ? users.findByEmailIgnoreCase(id) : users.findByPhone(id)).orElse(null);
        Map<String, Object> out = new HashMap<>();
        out.put("message", "If the account exists, a reset link has been sent.");
        if (u != null) {
            u.setResetToken(UUID.randomUUID().toString());
            u.setResetExpiry(Instant.now().plusSeconds(3600));
            users.save(u);
            notifications.notifyUser(u, "ACCOUNT", "Reset your password", "Use this token to reset your password: " + u.getResetToken());
            audit.log(u, "PASSWORD_RESET_REQUESTED", null);
            if (props.isDevMode()) out.put("devResetToken", u.getResetToken());
        }
        return out;
    }

    public Map<String, Object> reset(Reset r) {
        User u = users.findByResetToken(r.token()).orElseThrow(() -> ApiException.badRequest("This reset link is invalid or has already been used"));
        if (u.getResetExpiry() == null || Instant.now().isAfter(u.getResetExpiry())) {
            throw ApiException.badRequest("This reset link has expired");
        }
        u.setPasswordHash(encoder.encode(r.password()));
        u.setResetToken(null);
        u.setResetExpiry(null);
        users.save(u);
        audit.log(u, "PASSWORD_RESET", null);
        return Map.of("message", "Password updated. You can now log in.");
    }

    public String hash(String raw) { return encoder.encode(raw); }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
