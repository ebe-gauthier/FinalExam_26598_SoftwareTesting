package com.campus.events.controller;

import com.campus.events.dto.Requests.ProfileUpdate;
import com.campus.events.model.NotificationLog;
import com.campus.events.model.User;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.CurrencyService;
import com.campus.events.service.NotificationService;
import com.campus.events.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {
    private final UserService users;
    private final NotificationService notifications;
    private final CurrencyService currency;

    @Auth
    @PutMapping("/users/me")
    public User update(@RequestAttribute(AuthInterceptor.USER_ATTR) User me, @RequestBody ProfileUpdate p) {
        return users.update(me, p);
    }

    /** GDPR erasure request (NFR-12): personal data removed, anonymised transaction records retained. */
    @Auth
    @DeleteMapping("/users/me")
    public Map<String, String> deleteMe(@RequestAttribute(AuthInterceptor.USER_ATTR) User me) {
        users.anonymize(me, me, "self-service erasure request");
        return Map.of("message", "Your personal data has been deleted.");
    }

    @Auth
    @GetMapping("/users/me/notifications")
    public List<NotificationLog> myNotifications(@RequestAttribute(AuthInterceptor.USER_ATTR) User me) {
        return notifications.forUser(me.getId());
    }

    /** Static demo exchange rates relative to USD for multi-currency display. */
    @GetMapping("/config/rates")
    public Map<String, BigDecimal> rates() { return currency.rates(); }
}
