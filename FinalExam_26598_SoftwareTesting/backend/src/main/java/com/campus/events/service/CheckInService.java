package com.campus.events.service;

import com.campus.events.dto.Requests.*;
import com.campus.events.model.*;
import com.campus.events.repository.EventRepository;
import com.campus.events.repository.TicketRepository;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/**
 * REQ-19..REQ-22, NFR-3, NFR-6: QR validation, duplicate prevention, manual check-in and offline sync.
 * The VALID -> CHECKED_IN change is a single atomic update, so two scanners can never both admit the same ticket.
 */
@Service
@RequiredArgsConstructor
public class CheckInService {
    private final TicketRepository tickets;
    private final EventRepository events;
    private final QrService qr;
    private final MongoTemplate mongo;
    private final AuditService audit;

    public record ScanResult(String result, String message, String ticketId, String holder, String ticketType, Instant checkedInAt) {
        static ScanResult invalid(String msg) { return new ScanResult("INVALID", msg, null, null, null, null); }
    }

    private void assertCanScan(User user, Event e) {
        if (user.getRole() == Role.ORGANIZER && !user.getId().equals(e.getOrganizerId())) {
            throw ApiException.forbidden("You can only check in attendees of your own events");
        }
    }

    public ScanResult scan(User user, ScanRequest r) {
        Optional<QrService.Parsed> parsed = qr.verify(r.payload());
        if (parsed.isEmpty()) return ScanResult.invalid("Invalid ticket: signature does not match");
        Ticket t = tickets.findById(parsed.get().ticketId()).orElse(null);
        if (t == null) return ScanResult.invalid("Invalid ticket: not found");
        Event e = events.findById(t.getEventId()).orElse(null);
        if (e == null) return ScanResult.invalid("Invalid ticket: event not found");
        assertCanScan(user, e);
        if (r.eventId() != null && !r.eventId().isBlank() && !r.eventId().equals(t.getEventId())) {
            return ScanResult.invalid("Invalid ticket: this ticket is for \"" + t.getEventTitle() + "\"");
        }
        if (parsed.get().version() != t.getQrVersion()) return ScanResult.invalid("Invalid ticket: this QR code has been replaced by a newer one");
        if ("CANCELLED".equals(e.getStatus())) return ScanResult.invalid("Event cancelled");
        return admit(t, user, Instant.now(), false);
    }

    private ScanResult admit(Ticket t, User user, Instant when, boolean offline) {
        if ("REFUNDED".equals(t.getStatus())) return new ScanResult("INVALID", "Invalid ticket: refunded", t.getId(), t.getOwnerName(), t.getTicketTypeName(), null);
        Ticket updated = mongo.findAndModify(
                Query.query(Criteria.where("id").is(t.getId()).and("status").is("VALID")),
                new Update().set("status", "CHECKED_IN").set("checkedInAt", when).set("checkedInBy", user.getId()).set("offlineCheckIn", offline),
                FindAndModifyOptions.options().returnNew(true), Ticket.class);
        if (updated != null) {
            return new ScanResult("VALID", "Valid ticket. Welcome, " + updated.getOwnerName() + "!", t.getId(), t.getOwnerName(), t.getTicketTypeName(), when);
        }
        Ticket current = tickets.findById(t.getId()).orElse(t);
        if ("CHECKED_IN".equals(current.getStatus())) {
            return new ScanResult("DUPLICATE", "Duplicate: already checked in at " + current.getCheckedInAt(),
                    t.getId(), t.getOwnerName(), t.getTicketTypeName(), current.getCheckedInAt());
        }
        return new ScanResult("INVALID", "Invalid ticket: " + current.getStatus().toLowerCase(), t.getId(), t.getOwnerName(), t.getTicketTypeName(), null);
    }

    /** Fallback by ticket id, order id or attendee name (REQ-21). Several matches return candidates instead of admitting anyone. */
    public Map<String, Object> manual(User user, ManualCheckIn r) {
        Event e = events.findById(r.eventId()).orElseThrow(() -> ApiException.notFound("Event not found"));
        assertCanScan(user, e);
        if (r.ticketId() != null && !r.ticketId().isBlank()) {
            Ticket t = tickets.findById(r.ticketId()).filter(x -> x.getEventId().equals(r.eventId()))
                    .orElseThrow(() -> ApiException.notFound("Ticket not found for this event"));
            audit.log(user, "MANUAL_CHECKIN", "ticket=" + t.getId());
            return Map.of("result", admit(t, user, Instant.now(), false));
        }
        if (r.query() == null || r.query().isBlank()) throw ApiException.badRequest("Enter an attendee name or an order ID");
        String q = r.query().trim();
        List<Ticket> matches = new ArrayList<>(tickets.findByOrderId(q).stream().filter(t -> t.getEventId().equals(r.eventId())).toList());
        if (matches.isEmpty()) {
            matches = mongo.find(Query.query(Criteria.where("eventId").is(r.eventId())
                    .and("ownerName").regex(Pattern.quote(q), "i")), Ticket.class);
        }
        if (matches.isEmpty()) return Map.of("result", ScanResult.invalid("No ticket found for \"" + q + "\""), "candidates", List.of());
        if (matches.size() == 1) {
            audit.log(user, "MANUAL_CHECKIN", "ticket=" + matches.get(0).getId());
            return Map.of("result", admit(matches.get(0), user, Instant.now(), false));
        }
        return Map.of("result", new ScanResult("MULTIPLE", matches.size() + " tickets match. Choose one.", null, null, null, null),
                "candidates", matches);
    }

    /** Ticket list the scanner app caches for offline use (REQ-22). Contains payload hashes, never the signing secret. */
    public List<Map<String, Object>> manifest(User user, String eventId) {
        Event e = events.findById(eventId).orElseThrow(() -> ApiException.notFound("Event not found"));
        assertCanScan(user, e);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Ticket t : tickets.findByEventId(eventId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ticketId", t.getId());
            m.put("payloadHash", qr.hash(qr.payload(t.getId(), t.getQrVersion())));
            m.put("status", t.getStatus());
            m.put("holder", t.getOwnerName());
            m.put("ticketType", t.getTicketTypeName());
            out.add(m);
        }
        return out;
    }

    /** Uploads scans made offline. A ticket already admitted elsewhere with an earlier time is reported as a CONFLICT. */
    public List<Map<String, Object>> sync(User user, SyncRequest r) {
        Event e = events.findById(r.eventId()).orElseThrow(() -> ApiException.notFound("Event not found"));
        assertCanScan(user, e);
        List<Map<String, Object>> out = new ArrayList<>();
        for (OfflineScan s : r.scans()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("payload", s.payload());
            Optional<QrService.Parsed> p = qr.verify(s.payload());
            Ticket t = p.flatMap(x -> tickets.findById(x.ticketId())).orElse(null);
            if (t == null || !t.getEventId().equals(r.eventId()) || p.get().version() != t.getQrVersion()) {
                row.put("result", "INVALID");
                row.put("message", "Rejected on sync: invalid ticket");
            } else {
                ScanResult sr = admit(t, user, s.scannedAt() == null ? Instant.now() : s.scannedAt(), true);
                row.put("result", "DUPLICATE".equals(sr.result()) ? "CONFLICT" : sr.result());
                row.put("message", "DUPLICATE".equals(sr.result())
                        ? "Conflict: ticket was already admitted at " + sr.checkedInAt() + " (possibly at another gate)" : sr.message());
                row.put("ticketId", t.getId());
            }
            out.add(row);
        }
        audit.log(user, "OFFLINE_SYNC", "event=" + r.eventId() + " scans=" + r.scans().size());
        return out;
    }
}
