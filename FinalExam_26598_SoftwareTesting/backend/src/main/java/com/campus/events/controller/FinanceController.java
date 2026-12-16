package com.campus.events.controller;

import com.campus.events.model.Payout;
import com.campus.events.model.Role;
import com.campus.events.model.User;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.PayoutService;
import com.campus.events.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/organizer")
@Auth({Role.ORGANIZER, Role.ADMIN})
@RequiredArgsConstructor
public class FinanceController {
    private final PayoutService payouts;
    private final ReportService reports;

    @GetMapping("/payouts")
    public List<Payout> payouts(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return payouts.mine(user); }

    @GetMapping("/transactions")
    public List<Map<String, Object>> transactions(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return reports.transactions(user); }

    @GetMapping("/statement")
    public ResponseEntity<byte[]> statement(@RequestParam(defaultValue = "csv") String format, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return EventController.file(reports.exportTransactions(user, format));
    }
}
