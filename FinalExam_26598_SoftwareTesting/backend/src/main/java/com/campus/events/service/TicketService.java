package com.campus.events.service;

import com.campus.events.dto.TicketView;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** REQ-15/16: ticket wallet, signed QR, rotation, PDF and wallet-pass delivery. */
@Service
@RequiredArgsConstructor
public class TicketService {
    private final TicketRepository tickets;
    private final EventRepository events;
    private final QrService qr;
    private final TicketPdfService pdf;
    private final MongoTemplate mongo;
    private final AuditService audit;

    public TicketView view(Ticket t) {
        Event e = events.findById(t.getEventId()).orElse(null);
        return new TicketView(t, qr.payload(t.getId(), t.getQrVersion()),
                e == null ? null : e.getStartTime(), e == null ? null : e.getVenue(), e == null ? null : e.getStatus());
    }

    public List<TicketView> mine(User user) {
        return tickets.findByOwnerIdOrderByCreatedAtDesc(user.getId()).stream().map(this::view).toList();
    }

    public Ticket getOwned(String id, User user) {
        Ticket t = tickets.findById(id).orElseThrow(() -> ApiException.notFound("Ticket not found"));
        if (!t.getOwnerId().equals(user.getId()) && user.getRole() != Role.ADMIN) {
            Event e = events.findById(t.getEventId()).orElse(null);
            boolean organizer = e != null && user.getRole() == Role.ORGANIZER && user.getId().equals(e.getOrganizerId());
            if (!organizer) throw ApiException.forbidden("This is not your ticket");
        }
        return t;
    }

    /** Rotates the QR code: old codes (e.g. screenshots) stop validating immediately (NFR-10). */
    public TicketView rotate(String id, User user) {
        Ticket t = getOwned(id, user);
        if (!"VALID".equals(t.getStatus())) throw ApiException.conflict("Only unused tickets can be rotated");
        Ticket updated = mongo.findAndModify(
                Query.query(Criteria.where("id").is(id).and("status").is("VALID")),
                new Update().inc("qrVersion", 1), FindAndModifyOptions.options().returnNew(true), Ticket.class);
        if (updated == null) throw ApiException.conflict("Only unused tickets can be rotated");
        audit.log(user, "QR_ROTATED", "ticket=" + id);
        return view(updated);
    }

    public byte[] pdf(String id, User user) {
        Ticket t = getOwned(id, user);
        Event e = events.findById(t.getEventId()).orElseThrow(() -> ApiException.notFound("Event not found"));
        return pdf.build(t, e, qr.payload(t.getId(), t.getQrVersion()));
    }

    /** Wallet pass data for Apple Wallet (PassKit) and Google Wallet. Signing and upload use the provider SDKs (SRS 3.3). */
    public Map<String, Object> walletPass(String id, String platform, User user) {
        Ticket t = getOwned(id, user);
        Event e = events.findById(t.getEventId()).orElseThrow(() -> ApiException.notFound("Event not found"));
        Map<String, Object> pass = new LinkedHashMap<>();
        pass.put("platform", "google".equalsIgnoreCase(platform) ? "GOOGLE_WALLET" : "APPLE_WALLET");
        pass.put("serialNumber", t.getId());
        pass.put("eventName", e.getTitle());
        pass.put("startTime", e.getStartTime());
        pass.put("venue", e.getVenue());
        pass.put("holder", t.getOwnerName());
        pass.put("ticketType", t.getTicketTypeName());
        pass.put("barcode", Map.of("format", "QR", "message", qr.payload(t.getId(), t.getQrVersion())));
        return pass;
    }
}
