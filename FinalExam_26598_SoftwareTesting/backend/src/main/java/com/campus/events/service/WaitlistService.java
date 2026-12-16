package com.campus.events.service;

import com.campus.events.model.*;
import com.campus.events.repository.EventRepository;
import com.campus.events.repository.TicketTypeRepository;
import com.campus.events.repository.UserRepository;
import com.campus.events.repository.WaitlistEntryRepository;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/** REQ-25: waitlist for sold-out events with notification when tickets free up. */
@Service
@RequiredArgsConstructor
public class WaitlistService {
    private final WaitlistEntryRepository repo;
    private final TicketTypeRepository types;
    private final EventRepository events;
    private final UserRepository users;
    private final NotificationService notifications;

    public int available(String eventId) {
        return types.findByEventId(eventId).stream().mapToInt(TicketType::getAvailable).sum();
    }

    public WaitlistEntry join(String eventId, User user) {
        Event ev = events.findById(eventId).orElseThrow(() -> ApiException.notFound("Event not found"));
        if (!"PUBLISHED".equals(ev.getStatus())) throw ApiException.badRequest("This event is not on sale");
        if (available(eventId) > 0) throw ApiException.badRequest("Tickets are still available, you do not need the waitlist");
        if (repo.existsByEventIdAndUserId(eventId, user.getId())) throw ApiException.conflict("You are already on the waitlist");
        WaitlistEntry w = new WaitlistEntry();
        w.setEventId(eventId);
        w.setUserId(user.getId());
        w.setUserEmail(user.getEmail());
        return repo.save(w);
    }

    /** Notifies waitlisted users, in joining order, as many as there are free tickets. */
    public void notifyIfAvailable(String eventId) {
        int free = available(eventId);
        if (free <= 0) return;
        Event ev = events.findById(eventId).orElse(null);
        if (ev == null || !"PUBLISHED".equals(ev.getStatus())) return;
        List<WaitlistEntry> waiting = repo.findByEventIdAndNotifiedFalseOrderByCreatedAtAsc(eventId);
        for (WaitlistEntry w : waiting.stream().limit(free).toList()) {
            users.findById(w.getUserId()).ifPresent(u -> notifications.notifyUser(u, "WAITLIST",
                    "Tickets available: " + ev.getTitle(),
                    "Good news! Tickets for \"" + ev.getTitle() + "\" are available again. Book now before they sell out.", true, true));
            w.setNotified(true);
            repo.save(w);
        }
    }
}
