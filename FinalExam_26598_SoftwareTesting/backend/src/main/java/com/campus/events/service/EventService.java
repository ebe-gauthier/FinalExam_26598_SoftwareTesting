package com.campus.events.service;

import com.campus.events.dto.EventView;
import com.campus.events.dto.Requests.EventRequest;
import com.campus.events.model.*;
import com.campus.events.repository.*;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** REQ-6..REQ-10, BR-1, BR-5: event lifecycle and discovery. */
@Service
@RequiredArgsConstructor
public class EventService {
    private final EventRepository events;
    private final TicketTypeRepository types;
    private final TicketRepository tickets;
    private final UserRepository users;
    private final MongoTemplate mongo;
    private final RefundService refunds;
    private final NotificationService notifications;
    private final AuditService audit;

    // ---------- lookup ----------

    public Event get(String id) { return events.findById(id).orElseThrow(() -> ApiException.notFound("Event not found")); }

    /** Event the user may manage: its organizer or an admin. */
    public Event requireManaged(String id, User user) {
        Event e = get(id);
        if (user.getRole() != Role.ADMIN && !user.getId().equals(e.getOrganizerId())) {
            throw ApiException.forbidden("You can only manage your own events");
        }
        return e;
    }

    public EventView view(Event e) {
        List<TicketType> ts = types.findByEventId(e.getId());
        BigDecimal min = ts.stream().map(TicketType::getPrice).min(Comparator.naturalOrder()).orElse(null);
        BigDecimal max = ts.stream().map(TicketType::getPrice).max(Comparator.naturalOrder()).orElse(null);
        int avail = ts.stream().mapToInt(TicketType::getAvailable).sum();
        return new EventView(e, min, max, avail, !ts.isEmpty() && avail == 0);
    }

    /** Public: a visible event is PUBLISHED. Organizers and admins may also open their own non-public events. */
    public EventView getVisible(String id, User viewer) {
        Event e = get(id);
        boolean owner = viewer != null && (viewer.getRole() == Role.ADMIN || viewer.getId().equals(e.getOrganizerId()));
        boolean publicStatus = "PUBLISHED".equals(e.getStatus()) || "CANCELLED".equals(e.getStatus());
        if (!publicStatus && !owner) throw ApiException.notFound("Event not found");
        return view(e);
    }

    public List<EventView> mine(User user) {
        List<Event> list = user.getRole() == Role.ADMIN ? events.findAll() : events.findByOrganizerId(user.getId());
        list.sort(Comparator.comparing(Event::getStartTime));
        return list.stream().map(this::view).toList();
    }

    // ---------- search (REQ-10) ----------

    public List<EventView> search(String q, String category, String location, Instant from, Instant to,
                                  BigDecimal minPrice, BigDecimal maxPrice) {
        List<Criteria> c = new ArrayList<>();
        c.add(Criteria.where("status").is("PUBLISHED"));
        c.add(Criteria.where("startTime").gte(from != null ? from : Instant.now()));
        if (to != null) c.add(Criteria.where("startTime").lte(to));
        if (category != null && !category.isBlank()) {
            c.add(Criteria.where("category").regex("^" + Pattern.quote(category.trim()) + "$", "i"));
        }
        if (location != null && !location.isBlank()) {
            c.add(Criteria.where("location").regex(Pattern.quote(location.trim()), "i"));
        }
        if (q != null && !q.isBlank()) {
            String re = Pattern.quote(q.trim()); // user input is quoted, so it can never act as a regex/injection
            c.add(new Criteria().orOperator(
                    Criteria.where("title").regex(re, "i"),
                    Criteria.where("description").regex(re, "i"),
                    Criteria.where("venue").regex(re, "i")));
        }
        Query query = Query.query(new Criteria().andOperator(c.toArray(new Criteria[0]))).limit(200);
        List<Event> found = mongo.find(query, Event.class);
        found.sort(Comparator.comparing(Event::getStartTime));
        List<EventView> out = new ArrayList<>();
        for (Event e : found) {
            EventView v = view(e);
            if (minPrice != null && (v.getMinPrice() == null || v.getMaxPrice().compareTo(minPrice) < 0)) continue;
            if (maxPrice != null && (v.getMinPrice() == null || v.getMinPrice().compareTo(maxPrice) > 0)) continue;
            out.add(v);
        }
        return out;
    }

    // ---------- create / update ----------

    public List<Event> create(EventRequest r, User organizer) {
        validate(r);
        String recurrence = r.recurrence() == null ? "NONE" : r.recurrence().toUpperCase();
        if (!Set.of("NONE", "DAILY", "WEEKLY").contains(recurrence)) throw ApiException.badRequest("Recurrence must be NONE, DAILY or WEEKLY");
        int n = "NONE".equals(recurrence) ? 1 : (r.occurrences() == null ? 4 : r.occurrences());
        if (n < 1 || n > 52) throw ApiException.badRequest("Occurrences must be between 1 and 52");
        String series = "NONE".equals(recurrence) ? null : UUID.randomUUID().toString();
        Duration step = "DAILY".equals(recurrence) ? Duration.ofDays(1) : Duration.ofDays(7);
        List<Event> created = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Event e = new Event();
            apply(e, r);
            e.setStartTime(r.startTime().plus(step.multipliedBy(i)));
            if (r.endTime() != null) e.setEndTime(r.endTime().plus(step.multipliedBy(i)));
            e.setOrganizerId(organizer.getId());
            e.setOrganizerName(organizer.getName());
            e.setRecurrence(recurrence);
            e.setSeriesId(series);
            created.add(events.save(e));
        }
        audit.log(organizer, "EVENT_CREATED", created.get(0).getTitle() + " x" + n);
        return created;
    }

    public Event update(String id, EventRequest r, User user) {
        Event e = requireManaged(id, user);
        if ("CANCELLED".equals(e.getStatus())) throw ApiException.conflict("A cancelled event cannot be edited");
        validate(r);
        boolean changed = !e.getStartTime().equals(r.startTime()) || !Objects.equals(e.getVenue(), r.venue())
                || !Objects.equals(e.getLocation(), r.location());
        int sold = (int) tickets.countByEventIdAndStatusIn(id, List.of("VALID", "CHECKED_IN"));
        if (r.capacity() < sold) throw ApiException.badRequest("Capacity cannot be lower than the " + sold + " tickets already sold");
        int typeTotal = types.findByEventId(id).stream().mapToInt(TicketType::getQuantity).sum();
        if (r.capacity() < typeTotal) throw ApiException.badRequest("Capacity cannot be lower than the total ticket quantity (" + typeTotal + ")");
        apply(e, r);
        e.setStartTime(r.startTime());
        e.setEndTime(r.endTime());
        events.save(e);
        if (changed && "PUBLISHED".equals(e.getStatus())) {
            e.setReminderSent(false);
            events.save(e);
            notifyAttendees(e, "CHANGE", "Event updated: " + e.getTitle(),
                    "Details changed for \"" + e.getTitle() + "\". New date: " + e.getStartTime() + ", venue: " + e.getVenue() + ", " + e.getLocation() + ".");
        }
        return e;
    }

    // ---------- lifecycle ----------

    public Event publish(String id, User user) {
        Event e = requireManaged(id, user);
        if (user.getRole() == Role.ORGANIZER && !user.isOrganizerVerified()) {
            throw ApiException.forbidden("Only verified organizers can publish events. Please wait for admin verification.");
        }
        if ("CANCELLED".equals(e.getStatus()) || "SUSPENDED".equals(e.getStatus())) {
            throw ApiException.conflict("A " + e.getStatus().toLowerCase() + " event cannot be published");
        }
        e.setStatus("PUBLISHED");
        audit.log(user, "EVENT_PUBLISHED", e.getTitle());
        return events.save(e);
    }

    public Event unpublish(String id, User user) {
        Event e = requireManaged(id, user);
        if (!"PUBLISHED".equals(e.getStatus())) throw ApiException.conflict("Only a published event can be unpublished");
        e.setStatus("UNPUBLISHED");
        audit.log(user, "EVENT_UNPUBLISHED", e.getTitle());
        return events.save(e);
    }

    /** Cancels the event, refunds every valid ticket in full including the platform fee, and notifies all attendees (NFR-7). */
    public Event cancel(String id, User user) {
        Event e = requireManaged(id, user);
        if ("CANCELLED".equals(e.getStatus())) throw ApiException.conflict("This event is already cancelled");
        List<Ticket> valid = tickets.findByEventIdAndStatusIn(id, List.of("VALID"));
        Set<String> owners = new LinkedHashSet<>();
        tickets.findByEventIdAndStatusIn(id, List.of("VALID", "CHECKED_IN")).forEach(t -> owners.add(t.getOwnerId()));
        e.setStatus("CANCELLED");
        events.save(e);
        refunds.refundTickets(valid, true, "Event \"" + e.getTitle() + "\" was cancelled by the organizer");
        for (String ownerId : owners) {
            users.findById(ownerId).ifPresent(u -> notifications.notifyUser(u, "CANCELLATION", "Event cancelled: " + e.getTitle(),
                    "\"" + e.getTitle() + "\" has been cancelled. You will be refunded in full, including fees.", true, true));
        }
        audit.log(user, "EVENT_CANCELLED", e.getTitle());
        return e;
    }

    /** BR-5: admin may suspend events that violate policy. */
    public Event suspend(String id, User admin, boolean suspend) {
        Event e = get(id);
        e.setStatus(suspend ? "SUSPENDED" : "UNPUBLISHED");
        audit.log(admin, suspend ? "EVENT_SUSPENDED" : "EVENT_UNSUSPENDED", e.getTitle());
        return events.save(e);
    }

    public void notifyAttendees(Event e, String type, String subject, String body) {
        Set<String> owners = new LinkedHashSet<>();
        tickets.findByEventIdAndStatusIn(e.getId(), List.of("VALID", "CHECKED_IN")).forEach(t -> owners.add(t.getOwnerId()));
        for (String ownerId : owners) {
            users.findById(ownerId).ifPresent(u -> notifications.notifyUser(u, type, subject, body, false, true));
        }
    }

    public int announce(String id, String subject, String message, User user) {
        Event e = requireManaged(id, user);
        Set<String> owners = new LinkedHashSet<>();
        tickets.findByEventIdAndStatusIn(id, List.of("VALID", "CHECKED_IN")).forEach(t -> owners.add(t.getOwnerId()));
        for (String ownerId : owners) {
            users.findById(ownerId).ifPresent(u -> notifications.notifyUser(u, "ANNOUNCEMENT", subject, message, false, true));
        }
        audit.log(user, "ANNOUNCEMENT", e.getTitle() + " to " + owners.size());
        return owners.size();
    }

    // ---------- helpers ----------

    private void validate(EventRequest r) {
        if (r.startTime().isBefore(Instant.now())) throw ApiException.badRequest("Start date/time must be in the future");
        if (r.endTime() != null && !r.endTime().isAfter(r.startTime())) throw ApiException.badRequest("End time must be after the start time");
        if (r.refundWindowHours() != null && r.refundWindowHours() < 0) throw ApiException.badRequest("Refund window cannot be negative");
    }

    private void apply(Event e, EventRequest r) {
        e.setTitle(r.title().trim());
        e.setDescription(r.description().trim());
        e.setCategory(r.category().trim());
        e.setVenue(r.venue().trim());
        e.setLocation(r.location().trim());
        e.setImageUrl(r.imageUrl());
        e.setCapacity(r.capacity());
        if (r.currency() != null && !r.currency().isBlank()) e.setCurrency(r.currency().toUpperCase());
        if (r.refundWindowHours() != null) e.setRefundWindowHours(r.refundWindowHours());
    }
}
