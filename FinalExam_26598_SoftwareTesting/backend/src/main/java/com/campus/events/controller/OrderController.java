package com.campus.events.controller;

import com.campus.events.dto.TicketView;
import com.campus.events.model.Order;
import com.campus.events.model.User;
import com.campus.events.repository.OrderRepository;
import com.campus.events.repository.TicketRepository;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.RefundService;
import com.campus.events.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
@Auth
@RequiredArgsConstructor
public class OrderController {
    private final OrderRepository orders;
    private final TicketRepository tickets;
    private final RefundService refunds;
    private final TicketService ticketService;

    @GetMapping("/orders")
    public List<Map<String, Object>> myOrders(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Order o : orders.findByUserIdOrderByCreatedAtDesc(user.getId())) {
            List<TicketView> ts = tickets.findByOrderId(o.getId()).stream().map(ticketService::view).toList();
            out.add(Map.of("order", o, "tickets", ts));
        }
        return out;
    }

    @PostMapping("/orders/{id}/refund")
    public Map<String, Object> refund(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return refunds.requestRefund(id, user);
    }

    @GetMapping("/tickets")
    public List<TicketView> myTickets(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return ticketService.mine(user); }

    @PostMapping("/tickets/{id}/rotate")
    public TicketView rotate(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return ticketService.rotate(id, user); }

    @GetMapping("/tickets/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"ticket-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(ticketService.pdf(id, user));
    }

    @GetMapping("/tickets/{id}/wallet")
    public Map<String, Object> wallet(@PathVariable String id, @RequestParam(defaultValue = "apple") String platform,
                                      @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ticketService.walletPass(id, platform, user);
    }
}
