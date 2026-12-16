package com.campus.events.config;

import com.campus.events.model.*;
import com.campus.events.repository.*;
import com.campus.events.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Creates demo accounts and a sample event on first start (set app.seed=false to disable). */
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AppProperties props;
    private final UserRepository users;
    private final EventRepository events;
    private final TicketTypeRepository types;
    private final PromoCodeRepository promos;
    private final AuthService auth;

    @Override
    public void run(String... args) {
        if (!props.isSeed() || users.count() > 0) return;
        user("Platform Admin", "admin@tickets.local", "Admin@123", Role.ADMIN);
        User org = user("Demo Organizer", "organizer@tickets.local", "Organizer@123", Role.ORGANIZER);
        org.setOrganizerVerified(true);
        org.setPayoutAccount("DEMO-BANK-0001");
        users.save(org);
        user("Gate Staff", "staff@tickets.local", "Staff@1234", Role.STAFF);
        user("Demo Attendee", "attendee@tickets.local", "Attendee@123", Role.ATTENDEE);

        Event e = new Event();
        e.setTitle("Campus Tech Conference 2027");
        e.setDescription("A one-day conference with talks and workshops on software, AI and cloud.");
        e.setCategory("Conference");
        e.setVenue("Main Auditorium");
        e.setLocation("Kigali");
        e.setStartTime(Instant.now().plus(30, ChronoUnit.DAYS));
        e.setEndTime(Instant.now().plus(30, ChronoUnit.DAYS).plus(8, ChronoUnit.HOURS));
        e.setCapacity(300);
        e.setCurrency("USD");
        e.setOrganizerId(org.getId());
        e.setOrganizerName(org.getName());
        e.setStatus("PUBLISHED");
        e = events.save(e);
        type(e, "Standard", "25.00", 200, 4, null, null);
        type(e, "VIP", "60.00", 50, 6, 4, "50.00");

        PromoCode p = new PromoCode();
        p.setCode("WELCOME10");
        p.setPercentOff(BigDecimal.TEN);
        p.setCreatedBy(org.getId());
        promos.save(p);
        log.info("Seeded demo data. Accounts: admin@tickets.local / Admin@123, organizer@tickets.local / Organizer@123, "
                + "staff@tickets.local / Staff@1234, attendee@tickets.local / Attendee@123");
    }

    private User user(String name, String email, String pw, Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash(auth.hash(pw));
        u.setRole(role);
        u.setEmailVerified(true);
        u.setConsentAt(Instant.now());
        return users.save(u);
    }

    private void type(Event e, String name, String price, int qty, int limit, Integer groupMin, String groupPrice) {
        TicketType t = new TicketType();
        t.setEventId(e.getId());
        t.setName(name);
        t.setPrice(new BigDecimal(price));
        t.setQuantity(qty);
        t.setAvailable(qty);
        t.setPerUserLimit(limit);
        t.setGroupMinQty(groupMin);
        t.setGroupPrice(groupPrice == null ? null : new BigDecimal(groupPrice));
        types.save(t);
    }
}
