package com.campus.events.job;

import com.campus.events.model.Event;
import com.campus.events.model.Ticket;
import com.campus.events.repository.EventRepository;
import com.campus.events.repository.TicketRepository;
import com.campus.events.repository.UserRepository;
import com.campus.events.service.InventoryService;
import com.campus.events.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ScheduledJobs {
    private final InventoryService inventory;
    private final EventRepository events;
    private final TicketRepository tickets;
    private final UserRepository users;
    private final NotificationService notifications;

    /** REQ-17: expired reservation holds are released automatically. */
    @Scheduled(fixedDelay = 30_000)
    public void releaseExpiredHolds() { inventory.releaseExpired(); }

    /** REQ-23: reminder 24 hours before the event. Runs every 10 minutes; each event is reminded once. */
    @Scheduled(fixedDelay = 600_000, initialDelay = 60_000)
    public void sendReminders() {
        Instant now = Instant.now();
        for (Event e : events.findByStatus("PUBLISHED")) {
            if (e.isReminderSent()) continue;
            if (e.getStartTime().isAfter(now) && e.getStartTime().isBefore(now.plus(24, ChronoUnit.HOURS))) {
                Set<String> owners = new LinkedHashSet<>();
                List<Ticket> list = tickets.findByEventIdAndStatusIn(e.getId(), List.of("VALID"));
                list.forEach(t -> owners.add(t.getOwnerId()));
                for (String id : owners) {
                    users.findById(id).ifPresent(u -> notifications.notifyUser(u, "REMINDER", "Reminder: " + e.getTitle(),
                            "\"" + e.getTitle() + "\" starts at " + e.getStartTime() + " at " + e.getVenue() + ". Have your QR ticket ready.", true, true));
                }
                e.setReminderSent(true);
                events.save(e);
            }
        }
    }
}
