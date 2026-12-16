package com.campus.events.service;

import com.campus.events.config.AppProperties;
import com.campus.events.dto.Requests.*;
import com.campus.events.dto.TicketView;
import com.campus.events.model.*;
import com.campus.events.payment.PaymentGateway;
import com.campus.events.repository.*;
import com.campus.events.security.ApiException;
import com.campus.events.security.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * REQ-12..REQ-16: cart quote, reservation hold, payment and signed-ticket issuance.
 * Flow follows SRS Appendix B.3: reserve hold -> authorize payment -> issue signed QR -> notify.
 */
@Service
@RequiredArgsConstructor
public class CheckoutService {
    private final InventoryService inventory;
    private final TicketTypeRepository types;
    private final EventRepository events;
    private final ReservationRepository reservations;
    private final OrderRepository orders;
    private final TicketRepository tickets;
    private final PromoService promos;
    private final PaymentGateway gateway;
    private final CurrencyService currency;
    private final TicketService ticketService;
    private final NotificationService notifications;
    private final AppProperties props;
    private final RateLimiter limiter;
    private final AuditService audit;

    private record Resolved(List<PricingService.Item> items, Map<String, Event> eventMap, String currency) {}

    private Resolved resolve(List<CartLine> lines) {
        Map<String, Integer> merged = new LinkedHashMap<>();
        for (CartLine l : lines) merged.merge(l.ticketTypeId(), l.quantity(), Integer::sum);
        List<PricingService.Item> items = new ArrayList<>();
        Map<String, Event> eventMap = new HashMap<>();
        String cur = null;
        for (Map.Entry<String, Integer> e : merged.entrySet()) {
            TicketType t = types.findById(e.getKey()).orElseThrow(() -> ApiException.notFound("Ticket type not found"));
            Event ev = eventMap.computeIfAbsent(t.getEventId(), id -> events.findById(id).orElseThrow(() -> ApiException.notFound("Event not found")));
            if (cur == null) cur = ev.getCurrency();
            else if (!cur.equals(ev.getCurrency())) throw ApiException.badRequest("All tickets in one order must use the same currency");
            items.add(new PricingService.Item(t, e.getValue()));
        }
        return new Resolved(items, eventMap, cur);
    }

    /** Price preview without holding stock: totals, promo and conversion into the display currency. */
    public Map<String, Object> quote(QuoteRequest r) {
        Resolved res = resolve(r.lines());
        PromoCode promo = promos.resolve(r.promoCode());
        PricingService.Quote q = PricingService.quote(res.items(), promo, props.getCommissionRate());
        String target = r.currency() == null || r.currency().isBlank() ? res.currency() : r.currency().toUpperCase();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("lines", q.lines());
        out.put("subtotal", q.subtotal());
        out.put("discount", q.discount());
        out.put("platformFee", q.platformFee());
        out.put("total", q.total());
        out.put("currency", res.currency());
        out.put("chargeCurrency", target);
        out.put("chargeAmount", currency.convert(q.total(), res.currency(), target));
        out.put("promoCode", promo == null ? null : promo.getCode());
        return out;
    }

    public Reservation reserve(User user, ReserveRequest r) {
        limiter.check("reserve:" + user.getId(), props.getRateLimitPerMinute());
        resolve(r.lines()); // validates currency consistency
        return inventory.reserve(user, r.lines());
    }

    /** Lets a buyer abandon checkout and free the held tickets immediately. */
    public void cancelReservation(User user, String id) {
        Reservation res = reservations.findById(id).orElseThrow(() -> ApiException.notFound("Reservation not found"));
        if (!res.getUserId().equals(user.getId())) throw ApiException.forbidden("This reservation is not yours");
        inventory.release(id);
    }

    public Map<String, Object> checkout(User user, CheckoutRequest r, String ip) {
        limiter.check("checkout:" + user.getId(), props.getRateLimitPerMinute());
        Reservation res = reservations.findById(r.reservationId()).orElseThrow(() -> ApiException.notFound("Reservation not found"));
        if (!res.getUserId().equals(user.getId())) throw ApiException.forbidden("This reservation is not yours");
        if (!"ACTIVE".equals(res.getStatus()) || res.getExpiresAt().isBefore(java.time.Instant.now())) {
            inventory.release(res.getId());
            throw new ApiException(HttpStatus.GONE, "Your reservation has expired. Please add the tickets to your cart again.");
        }
        List<CartLine> lines = res.getLines().stream().map(l -> new CartLine(l.getTicketTypeId(), l.getQuantity())).toList();
        Resolved rs;
        PromoCode promo;
        PricingService.Quote q;
        try {
            rs = resolve(lines);
            for (Event ev : rs.eventMap().values()) {
                if (!"PUBLISHED".equals(ev.getStatus())) throw ApiException.conflict("\"" + ev.getTitle() + "\" is no longer on sale");
            }
            promo = promos.resolve(r.promoCode());
            q = PricingService.quote(rs.items(), promo, props.getCommissionRate());
        } catch (ApiException e) {
            inventory.release(res.getId());
            throw e;
        }
        String chargeCur = r.currency() == null || r.currency().isBlank() ? rs.currency() : r.currency().toUpperCase();
        BigDecimal chargeAmt = currency.convert(q.total(), rs.currency(), chargeCur);

        Order order = new Order();
        order.setUserId(user.getId());
        order.setUserName(user.getName());
        order.setUserEmail(user.getEmail());
        order.setCurrency(rs.currency());
        order.setChargeCurrency(chargeCur);
        order.setChargeAmount(chargeAmt);
        order.setSubtotal(q.subtotal());
        order.setDiscount(q.discount());
        order.setPlatformFee(q.platformFee());
        order.setTotal(q.total());
        order.setPromoCode(promo == null ? null : promo.getCode());
        order.setPaymentMethod(r.paymentMethod());
        for (PricingService.PricedLine pl : q.lines()) {
            TicketType t = types.findById(pl.ticketTypeId()).orElseThrow();
            order.getLines().add(new Order.Line(pl.eventId(), rs.eventMap().get(pl.eventId()).getTitle(), t.getId(), t.getName(),
                    pl.quantity(), pl.unitPrice(), pl.lineTotal()));
        }
        orders.save(order);

        PaymentGateway.Result pay;
        try {
            pay = chargeAmt.signum() == 0
                    ? new PaymentGateway.Result(true, "free_" + order.getId(), "OK")
                    : gateway.charge(r.paymentMethod(), r.paymentToken(), chargeAmt, chargeCur, order.getId());
        } catch (ApiException e) {
            order.setStatus("FAILED");
            orders.save(order);
            inventory.release(res.getId());
            throw e;
        }
        if (!pay.success()) {
            order.setStatus("FAILED");
            orders.save(order);
            inventory.release(res.getId()); // hold released, stock restored (SRS 4.3.2)
            audit.log(user, "PAYMENT_FAILED", "order=" + order.getId(), ip, false);
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, pay.message() + ". You have not been charged; your tickets were released.");
        }
        order.setPaymentRef(pay.reference());

        if (inventory.consume(res.getId()) == null) { // hold expired while paying
            gateway.refund(pay.reference(), chargeAmt, chargeCur);
            order.setStatus("FAILED");
            orders.save(order);
            throw new ApiException(HttpStatus.GONE, "Your reservation expired during payment. The payment was refunded.");
        }
        if (promo != null && !promos.consume(promo)) {
            // promo limit reached concurrently; keep the sale (price already agreed) - usage is only a soft limit here
        }
        order.setStatus("PAID");
        orders.save(order);

        List<Ticket> issued = issueTickets(order, q, user);
        List<TicketView> views = issued.stream().map(ticketService::view).toList();
        notifications.notifyUser(user, "CONFIRMATION", "Your tickets for " + describe(order),
                "Thank you! Your order " + order.getId() + " is confirmed. " + issued.size() + " ticket(s) are in your wallet.", true, false);
        notifications.notifyUser(user, "RECEIPT", "Receipt for order " + order.getId(),
                "Total " + order.getTotal() + " " + order.getCurrency() + " (charged " + chargeAmt + " " + chargeCur + ").");
        audit.log(user, "ORDER_PAID", "order=" + order.getId(), ip, true);
        return Map.of("order", order, "tickets", views);
    }

    private List<Ticket> issueTickets(Order order, PricingService.Quote q, User user) {
        BigDecimal net = q.subtotal().subtract(q.discount());
        List<Ticket> out = new ArrayList<>();
        BigDecimal feeLeft = q.platformFee();
        List<Ticket> all = new ArrayList<>();
        for (PricingService.PricedLine pl : q.lines()) {
            BigDecimal lineNet = pl.lineTotal().subtract(pl.discount());
            BigDecimal assigned = BigDecimal.ZERO;
            for (int i = 0; i < pl.quantity(); i++) {
                BigDecimal price = (i == pl.quantity() - 1)
                        ? lineNet.subtract(assigned)
                        : lineNet.divide(BigDecimal.valueOf(pl.quantity()), 2, RoundingMode.DOWN);
                assigned = assigned.add(price);
                Order.Line ol = order.getLines().stream().filter(x -> x.getTicketTypeId().equals(pl.ticketTypeId())).findFirst().orElseThrow();
                Ticket t = new Ticket();
                t.setOrderId(order.getId());
                t.setEventId(pl.eventId());
                t.setEventTitle(ol.getEventTitle());
                t.setTicketTypeId(pl.ticketTypeId());
                t.setTicketTypeName(ol.getTicketTypeName());
                t.setOwnerId(user.getId());
                t.setOwnerName(user.getName());
                t.setOwnerEmail(user.getEmail());
                t.setPricePaid(price);
                t.setCurrency(order.getCurrency());
                all.add(t);
            }
        }
        // distribute the platform fee proportionally to ticket price; last ticket takes the rounding remainder
        for (int i = 0; i < all.size(); i++) {
            Ticket t = all.get(i);
            BigDecimal fee = (i == all.size() - 1) ? feeLeft
                    : (net.signum() == 0 ? BigDecimal.ZERO
                    : q.platformFee().multiply(t.getPricePaid()).divide(net, 2, RoundingMode.DOWN));
            t.setFeePaid(fee);
            feeLeft = feeLeft.subtract(fee);
            out.add(tickets.save(t));
        }
        return out;
    }

    private String describe(Order o) {
        return o.getLines().isEmpty() ? "your order" : o.getLines().get(0).getEventTitle();
    }
}
