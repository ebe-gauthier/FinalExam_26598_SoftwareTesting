package com.campus.events.controller;

import com.campus.events.dto.Requests.*;
import com.campus.events.model.Reservation;
import com.campus.events.model.User;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.CheckoutService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CheckoutController {
    private final CheckoutService checkout;

    /** Price preview for the cart; no stock is held. Public so guests can see totals. */
    @PostMapping("/cart/quote")
    public Map<String, Object> quote(@Valid @RequestBody QuoteRequest r) { return checkout.quote(r); }

    @Auth
    @PostMapping("/checkout/reserve")
    public ResponseEntity<Reservation> reserve(@Valid @RequestBody ReserveRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(checkout.reserve(user, r));
    }

    @Auth
    @DeleteMapping("/checkout/reservations/{id}")
    public ResponseEntity<Void> cancelReservation(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        checkout.cancelReservation(user, id);
        return ResponseEntity.noContent().build();
    }

    @Auth
    @PostMapping("/checkout")
    public ResponseEntity<Map<String, Object>> pay(@Valid @RequestBody CheckoutRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user,
                                                   HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(checkout.checkout(user, r, req.getRemoteAddr()));
    }
}
