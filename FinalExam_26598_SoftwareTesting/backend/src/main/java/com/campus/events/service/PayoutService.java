package com.campus.events.service;

import com.campus.events.model.*;
import com.campus.events.repository.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * REQ-30, REQ-31, BR-4: payouts are created only after the event has ended AND its refund window has closed.
 * Commission = platform fees collected from buyers (rate is configurable, TBD-3). Each payout carries an invoice number.
 */
@Service
@RequiredArgsConstructor
public class PayoutService {
    private static final Logger log = LoggerFactory.getLogger(PayoutService.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final EventRepository events;
    private final TicketRepository tickets;
    private final PayoutRepository payouts;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;

    public static Instant eligibleAt(Event e) {
        Instant end = e.getEndTime() != null ? e.getEndTime() : e.getStartTime().plus(3, ChronoUnit.HOURS);
        Instant refundClose = RefundService.refundDeadline(e);
        return end.isAfter(refundClose) ? end : refundClose;
    }

    /** Pure calculation, exposed for unit tests: gross, refunds, commission and net for a set of tickets. */
    private static BigDecimal money(BigDecimal v) { return v.setScale(2, java.math.RoundingMode.HALF_UP); }

    public static Map<String, BigDecimal> calculate(List<Ticket> list) {
        BigDecimal gross = BigDecimal.ZERO, refunds = BigDecimal.ZERO, commission = BigDecimal.ZERO;
        for (Ticket t : list) {
            gross = gross.add(t.getPricePaid());
            if ("REFUNDED".equals(t.getStatus())) refunds = refunds.add(t.getPricePaid());
            if (!t.isFeeRefunded()) commission = commission.add(t.getFeePaid());
        }
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("gross", money(gross));
        m.put("refunds", money(refunds));
        m.put("commission", money(commission));
        m.put("net", money(gross.subtract(refunds)));
        return m;
    }

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 120_000)
    public void scheduled() {
        int n = run(null).size();
        if (n > 0) log.info("Created {} payouts", n);
    }

    /** Creates payouts for every eligible event that has none yet. */
    public List<Payout> run(User admin) {
        Instant now = Instant.now();
        List<Payout> created = new ArrayList<>();
        for (Event e : events.findAll()) {
            if (!Set.of("PUBLISHED", "UNPUBLISHED").contains(e.getStatus())) continue;
            if (now.isBefore(eligibleAt(e)) || payouts.existsByEventId(e.getId())) continue;
            List<Ticket> list = tickets.findByEventId(e.getId());
            if (list.isEmpty()) continue;
            Map<String, BigDecimal> c = calculate(list);
            User org = users.findById(e.getOrganizerId()).orElse(null);
            Payout p = new Payout();
            p.setEventId(e.getId());
            p.setEventTitle(e.getTitle());
            p.setOrganizerId(e.getOrganizerId());
            p.setCurrency(e.getCurrency());
            p.setGrossSales(c.get("gross"));
            p.setRefunds(c.get("refunds"));
            p.setCommission(c.get("commission"));
            p.setNetPayout(c.get("net"));
            boolean hasAccount = org != null && org.getPayoutAccount() != null && !org.getPayoutAccount().isBlank();
            p.setStatus(hasAccount ? "RELEASED" : "HELD");
            p.setInvoiceNumber("INV-" + DAY.format(now) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
            created.add(payouts.save(p));
            if (org != null) {
                notifications.notifyUser(org, "PAYOUT", "Payout for " + e.getTitle(), hasAccount
                        ? "Your payout of " + p.getNetPayout() + " " + p.getCurrency() + " was released. Invoice " + p.getInvoiceNumber() + "."
                        : "Your payout is on hold: please add a valid payout account in your profile. Invoice " + p.getInvoiceNumber() + ".");
            }
        }
        if (admin != null) audit.log(admin, "PAYOUTS_RUN", "created=" + created.size());
        return created;
    }

    public List<Payout> mine(User user) {
        return user.getRole() == Role.ADMIN ? payouts.findAll() : payouts.findByOrganizerIdOrderByCreatedAtDesc(user.getId());
    }
}
