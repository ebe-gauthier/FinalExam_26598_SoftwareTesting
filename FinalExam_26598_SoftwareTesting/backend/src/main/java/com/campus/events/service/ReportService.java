package com.campus.events.service;

import com.campus.events.model.*;
import com.campus.events.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

/** REQ-26..REQ-29, REQ-32: dashboards, statistics, CSV/Excel export, platform analytics, statements. */
@Service
@RequiredArgsConstructor
public class ReportService {
    private static final List<String> ACTIVE = List.of("VALID", "CHECKED_IN");

    private final EventService eventService;
    private final TicketTypeRepository types;
    private final TicketRepository tickets;
    private final EventRepository events;
    private final PayoutRepository payouts;
    private final UserService userService;

    public record ExportFile(byte[] bytes, String filename, String contentType) {}

    /** Real-time sales dashboard for one event (REQ-26) plus attendance statistics (REQ-27). */
    public Map<String, Object> eventReport(String eventId, User user) {
        Event e = eventService.requireManaged(eventId, user);
        List<Ticket> all = tickets.findByEventId(eventId);
        List<Map<String, Object>> perType = new ArrayList<>();
        BigDecimal revenue = BigDecimal.ZERO;
        int sold = 0, remaining = 0, held = 0;
        for (TicketType tt : types.findByEventId(eventId)) {
            List<Ticket> mine = all.stream().filter(t -> tt.getId().equals(t.getTicketTypeId()) && ACTIVE.contains(t.getStatus())).toList();
            BigDecimal rev = mine.stream().map(Ticket::getPricePaid).reduce(BigDecimal.ZERO, BigDecimal::add);
            int soldN = mine.size();
            int heldN = Math.max(0, tt.getQuantity() - tt.getAvailable() - soldN);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ticketTypeId", tt.getId());
            m.put("name", tt.getName());
            m.put("price", tt.getPrice());
            m.put("quantity", tt.getQuantity());
            m.put("sold", soldN);
            m.put("held", heldN);
            m.put("remaining", tt.getAvailable());
            m.put("revenue", rev);
            perType.add(m);
            revenue = revenue.add(rev);
            sold += soldN;
            remaining += tt.getAvailable();
            held += heldN;
        }
        int checkedIn = (int) all.stream().filter(t -> "CHECKED_IN".equals(t.getStatus())).count();
        BigDecimal refunded = all.stream().filter(t -> "REFUNDED".equals(t.getStatus())).map(Ticket::getPricePaid).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("eventId", e.getId());
        out.put("title", e.getTitle());
        out.put("status", e.getStatus());
        out.put("currency", e.getCurrency());
        out.put("capacity", e.getCapacity());
        out.put("revenue", revenue);
        out.put("ticketsSold", sold);
        out.put("ticketsHeld", held);
        out.put("ticketsRemaining", remaining);
        out.put("refundedAmount", refunded);
        out.put("checkedIn", checkedIn);
        out.put("notCheckedIn", sold - checkedIn);
        out.put("checkInRate", sold == 0 ? 0 : BigDecimal.valueOf(checkedIn * 100.0 / sold).setScale(1, RoundingMode.HALF_UP));
        out.put("ticketTypes", perType);
        out.put("generatedAt", Instant.now());
        return out;
    }

    public ExportFile export(String eventId, String format, User user) {
        Event e = eventService.requireManaged(eventId, user);
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Ticket ID", "Order ID", "Ticket type", "Holder", "Email", "Price paid", "Currency", "Status", "Checked in at"));
        for (Ticket t : tickets.findByEventId(eventId)) {
            rows.add(List.of(t.getId(), t.getOrderId(), nz(t.getTicketTypeName()), nz(t.getOwnerName()), nz(t.getOwnerEmail()),
                    t.getPricePaid().toPlainString(), nz(t.getCurrency()), t.getStatus(),
                    t.getCheckedInAt() == null ? "" : t.getCheckedInAt().toString()));
        }
        return render(rows, format, "event-" + e.getId() + "-report");
    }

    /** Transaction history for an organizer, with totals (REQ-32). */
    public List<Map<String, Object>> transactions(User user) {
        List<Event> mine = user.getRole() == Role.ADMIN ? events.findAll() : events.findByOrganizerId(user.getId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Event e : mine) {
            for (Ticket t : tickets.findByEventId(e.getId())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("date", t.getCreatedAt());
                m.put("event", e.getTitle());
                m.put("ticketId", t.getId());
                m.put("ticketType", t.getTicketTypeName());
                m.put("amount", t.getPricePaid());
                m.put("platformFee", t.getFeePaid());
                m.put("currency", t.getCurrency());
                m.put("status", t.getStatus());
                out.add(m);
            }
        }
        out.sort((a, b) -> ((Instant) b.get("date")).compareTo((Instant) a.get("date")));
        return out;
    }

    public ExportFile exportTransactions(User user, String format) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Date", "Event", "Ticket ID", "Ticket type", "Amount", "Platform fee", "Currency", "Status"));
        for (Map<String, Object> m : transactions(user)) {
            rows.add(List.of(String.valueOf(m.get("date")), String.valueOf(m.get("event")), String.valueOf(m.get("ticketId")),
                    String.valueOf(m.get("ticketType")), String.valueOf(m.get("amount")), String.valueOf(m.get("platformFee")),
                    String.valueOf(m.get("currency")), String.valueOf(m.get("status"))));
        }
        return render(rows, format, "financial-statement");
    }

    /** Platform-wide analytics for the admin (REQ-29). */
    public Map<String, Object> platform() {
        List<Ticket> all = tickets.findAll();
        BigDecimal commission = all.stream().filter(t -> !t.isFeeRefunded())
                .map(Ticket::getFeePaid).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal gross = all.stream().filter(t -> ACTIVE.contains(t.getStatus())).map(Ticket::getPricePaid).reduce(BigDecimal.ZERO, BigDecimal::add);
        long activeEvents = events.findByStatus("PUBLISHED").stream().filter(e -> e.getStartTime().isAfter(Instant.now())).count();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("commission", commission);
        out.put("grossTicketSales", gross);
        out.put("ticketsSold", all.stream().filter(t -> ACTIVE.contains(t.getStatus())).count());
        out.put("activeEvents", activeEvents);
        out.put("totalEvents", events.count());
        out.put("totalUsers", userService.count());
        out.put("userGrowth", userService.growth());
        out.put("note", "Amounts are summed in each event's own currency; convert before comparing across currencies.");
        return out;
    }

    // ---------- output ----------

    private ExportFile render(List<List<String>> rows, String format, String base) {
        if ("excel".equalsIgnoreCase(format) || "xls".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder("<html><head><meta charset=\"UTF-8\"></head><body><table border=\"1\">");
            for (List<String> r : rows) {
                sb.append("<tr>");
                for (String c : r) sb.append("<td>").append(html(safe(c))).append("</td>");
                sb.append("</tr>");
            }
            sb.append("</table></body></html>");
            return new ExportFile(sb.toString().getBytes(StandardCharsets.UTF_8), base + ".xls", "application/vnd.ms-excel");
        }
        StringBuilder sb = new StringBuilder("﻿");
        for (List<String> r : rows) {
            StringJoiner j = new StringJoiner(",");
            for (String c : r) j.add(csv(safe(c)));
            sb.append(j).append("\r\n");
        }
        return new ExportFile(sb.toString().getBytes(StandardCharsets.UTF_8), base + ".csv", "text/csv; charset=UTF-8");
    }

    /** Neutralises spreadsheet formula injection from user-supplied names. */
    private static String safe(String s) {
        if (s == null) return "";
        return !s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 && !s.matches("^-?\\d+(\\.\\d+)?$") ? "'" + s : s;
    }

    private static String csv(String s) { return "\"" + s.replace("\"", "\"\"") + "\""; }
    private static String html(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    private static String nz(String s) { return s == null ? "" : s; }
}
