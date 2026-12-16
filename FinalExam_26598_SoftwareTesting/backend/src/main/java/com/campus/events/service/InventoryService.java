package com.campus.events.service;

import com.campus.events.config.AppProperties;
import com.campus.events.dto.Requests.CartLine;
import com.campus.events.model.*;
import com.campus.events.repository.EventRepository;
import com.campus.events.repository.ReservationRepository;
import com.campus.events.repository.TicketRepository;
import com.campus.events.repository.TicketTypeRepository;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

/**
 * Transactional inventory and reservation holds (REQ-17, NFR-2, NFR-5).
 * Overselling is prevented with an atomic conditional update on TicketType.available:
 * the decrement only succeeds when enough stock remains, so concurrent buyers cannot oversell.
 */
@Service
@RequiredArgsConstructor
public class InventoryService {
    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final MongoTemplate mongo;
    private final AppProperties props;
    private final TicketTypeRepository types;
    private final EventRepository events;
    private final TicketRepository tickets;
    private final ReservationRepository reservations;
    private final WaitlistService waitlist;

    /** Atomically takes qty tickets from stock. Returns false when not enough remain. */
    public boolean take(String ticketTypeId, int qty) {
        long n = mongo.updateFirst(
                Query.query(Criteria.where("id").is(ticketTypeId).and("available").gte(qty)),
                new Update().inc("available", -qty), TicketType.class).getModifiedCount();
        return n == 1;
    }

    public void giveBack(String ticketTypeId, int qty) {
        mongo.updateFirst(Query.query(Criteria.where("id").is(ticketTypeId)),
                new Update().inc("available", qty), TicketType.class);
    }

    /** Validates the cart and places a temporary hold on the tickets. */
    public Reservation reserve(User user, List<CartLine> rawLines) {
        Map<String, Integer> merged = new LinkedHashMap<>();
        for (CartLine l : rawLines) {
            if (l.quantity() < 1) throw ApiException.badRequest("Quantity must be at least 1");
            merged.merge(l.ticketTypeId(), l.quantity(), Integer::sum);
        }
        Instant now = Instant.now();
        List<Reservation.Line> lines = new ArrayList<>();
        Map<String, TicketType> typeMap = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : merged.entrySet()) {
            TicketType t = types.findById(e.getKey()).orElseThrow(() -> ApiException.notFound("Ticket type not found"));
            Event ev = events.findById(t.getEventId()).orElseThrow(() -> ApiException.notFound("Event not found"));
            if (!"PUBLISHED".equals(ev.getStatus())) throw ApiException.badRequest("\"" + ev.getTitle() + "\" is not on sale");
            if (ev.getStartTime().isBefore(now)) throw ApiException.badRequest("\"" + ev.getTitle() + "\" has already started");
            if (t.getSaleStart() != null && now.isBefore(t.getSaleStart())) throw ApiException.badRequest("Sales for " + t.getName() + " have not opened yet");
            if (t.getSaleEnd() != null && now.isAfter(t.getSaleEnd())) throw ApiException.badRequest("Sales for " + t.getName() + " have closed");
            int qty = e.getValue();
            int already = (int) tickets.countByOwnerIdAndTicketTypeIdAndStatusIn(user.getId(), t.getId(), List.of("VALID", "CHECKED_IN"));
            for (Reservation r : reservations.findByUserIdAndStatus(user.getId(), "ACTIVE")) {
                for (Reservation.Line rl : r.getLines()) if (rl.getTicketTypeId().equals(t.getId())) already += rl.getQuantity();
            }
            if (already + qty > t.getPerUserLimit()) {
                throw ApiException.badRequest("Limit of " + t.getPerUserLimit() + " tickets per user for " + t.getName()
                        + " (you already have " + already + ")");
            }
            typeMap.put(t.getId(), t);
            lines.add(new Reservation.Line(t.getEventId(), t.getId(), qty));
        }
        // take stock atomically, rolling back if any line fails
        List<Reservation.Line> taken = new ArrayList<>();
        for (Reservation.Line l : lines) {
            if (take(l.getTicketTypeId(), l.getQuantity())) {
                taken.add(l);
            } else {
                taken.forEach(x -> giveBack(x.getTicketTypeId(), x.getQuantity()));
                throw ApiException.conflict("Sorry, " + typeMap.get(l.getTicketTypeId()).getName() + " is sold out or does not have enough tickets left");
            }
        }
        Reservation r = new Reservation();
        r.setUserId(user.getId());
        r.setLines(lines);
        r.setExpiresAt(now.plusSeconds(props.getHoldMinutes() * 60L));
        return reservations.save(r);
    }

    /** Releases an ACTIVE hold exactly once and returns its tickets to stock. */
    public boolean release(String reservationId) {
        Reservation old = mongo.findAndModify(
                Query.query(Criteria.where("id").is(reservationId).and("status").is("ACTIVE")),
                new Update().set("status", "RELEASED"), FindAndModifyOptions.options().returnNew(false), Reservation.class);
        if (old == null) return false;
        Set<String> eventIds = new HashSet<>();
        for (Reservation.Line l : old.getLines()) {
            giveBack(l.getTicketTypeId(), l.getQuantity());
            eventIds.add(l.getEventId());
        }
        eventIds.forEach(waitlist::notifyIfAvailable);
        return true;
    }

    /** Marks an unexpired ACTIVE hold as consumed by a successful payment. Returns null if it expired or was released. */
    public Reservation consume(String reservationId) {
        return mongo.findAndModify(
                Query.query(Criteria.where("id").is(reservationId).and("status").is("ACTIVE")
                        .and("expiresAt").gt(Instant.now())),
                new Update().set("status", "CONSUMED"), FindAndModifyOptions.options().returnNew(true), Reservation.class);
    }

    /** Releases every expired hold (REQ-17: expired holds are released automatically). */
    public int releaseExpired() {
        List<Reservation> expired = reservations.findByStatusAndExpiresAtBefore("ACTIVE", Instant.now());
        int n = 0;
        for (Reservation r : expired) if (release(r.getId())) n++;
        if (n > 0) log.info("Released {} expired reservation holds", n);
        return n;
    }
}
