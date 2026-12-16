package com.campus.events.service;

import com.campus.events.model.*;
import com.campus.events.payment.PaymentGateway;
import com.campus.events.repository.*;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** REQ-18, BR-3: refunds and cancellations according to the event policy. */
@Service
@RequiredArgsConstructor
public class RefundService {
    private final TicketRepository tickets;
    private final OrderRepository orders;
    private final EventRepository events;
    private final UserRepository users;
    private final PaymentGateway gateway;
    private final InventoryService inventory;
    private final WaitlistService waitlist;
    private final NotificationService notifications;
    private final AuditService audit;
    private final MongoTemplate mongo;

    public static Instant refundDeadline(Event e) {
        return e.getStartTime().minus(e.getRefundWindowHours(), ChronoUnit.HOURS);
    }

    /** Attendee asks to refund every unused ticket of an order. The platform fee is kept (BR-3). */
    public Map<String, Object> requestRefund(String orderId, User user) {
        Order order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order not found"));
        if (!order.getUserId().equals(user.getId())) throw ApiException.forbidden("This is not your order");
        List<Ticket> refundable = tickets.findByOrderId(orderId).stream().filter(t -> "VALID".equals(t.getStatus())).toList();
        if (refundable.isEmpty()) throw ApiException.badRequest("There are no refundable tickets in this order");
        Map<String, Event> cache = new HashMap<>();
        for (Ticket t : refundable) {
            Event ev = cache.computeIfAbsent(t.getEventId(), id -> events.findById(id).orElseThrow(() -> ApiException.notFound("Event not found")));
            if (Instant.now().isAfter(refundDeadline(ev))) {
                throw ApiException.badRequest("The refund window for \"" + ev.getTitle() + "\" has closed (refunds are allowed until "
                        + ev.getRefundWindowHours() + " hours before the event starts)");
            }
        }
        BigDecimal amount = refundTickets(refundable, false, "Refund requested by attendee");
        audit.log(user, "REFUND", "order=" + orderId + " amount=" + amount);
        return Map.of("message", "Refund processed. The platform fee is non-refundable.", "refunded", amount, "currency", order.getCurrency());
    }

    /**
     * Refunds the given tickets. includeFee=true is used when the organizer cancels the event (BR-3).
     * Each ticket changes VALID -> REFUNDED atomically, so a ticket can never be refunded twice.
     * Returns the refunded amount in the event currency.
     */
    public BigDecimal refundTickets(List<Ticket> toRefund, boolean includeFee, String reason) {
        BigDecimal totalRefunded = BigDecimal.ZERO;
        Map<String, List<Ticket>> byOrder = new LinkedHashMap<>();
        for (Ticket t : toRefund) byOrder.computeIfAbsent(t.getOrderId(), k -> new ArrayList<>()).add(t);
        Set<String> eventIds = new HashSet<>();

        for (Map.Entry<String, List<Ticket>> en : byOrder.entrySet()) {
            Order order = orders.findById(en.getKey()).orElse(null);
            if (order == null) continue;
            BigDecimal sum = BigDecimal.ZERO;
            for (Ticket t : en.getValue()) {
                long n = mongo.updateFirst(
                        Query.query(Criteria.where("id").is(t.getId()).and("status").is("VALID")),
                        new Update().set("status", "REFUNDED").set("feeRefunded", includeFee), Ticket.class).getModifiedCount();
                if (n != 1) continue;
                inventory.giveBack(t.getTicketTypeId(), 1);
                eventIds.add(t.getEventId());
                sum = sum.add(t.getPricePaid());
                if (includeFee) sum = sum.add(t.getFeePaid());
            }
            if (sum.signum() > 0) {
                BigDecimal ratio = order.getTotal().signum() == 0 ? BigDecimal.ONE
                        : order.getChargeAmount().divide(order.getTotal(), 10, RoundingMode.HALF_UP);
                BigDecimal chargeRefund = sum.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
                gateway.refund(order.getPaymentRef(), chargeRefund, order.getChargeCurrency());
            }
            order.setRefundedAmount(order.getRefundedAmount().add(sum));
            boolean allGone = tickets.findByOrderId(order.getId()).stream().allMatch(t -> "REFUNDED".equals(t.getStatus()));
            order.setStatus(allGone ? "REFUNDED" : "PARTIALLY_REFUNDED");
            orders.save(order);
            totalRefunded = totalRefunded.add(sum);
            final BigDecimal shown = sum;
            users.findById(order.getUserId()).ifPresent(u -> notifications.notifyUser(u, "RECEIPT", "Refund processed",
                    reason + ". Refunded " + shown + " " + order.getCurrency() + " to your original payment method."));
        }
        eventIds.forEach(waitlist::notifyIfAvailable);
        return totalRefunded;
    }
}
