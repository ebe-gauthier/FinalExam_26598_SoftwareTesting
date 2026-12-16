package com.campus.events.service;

import com.campus.events.dto.Requests.*;
import com.campus.events.model.*;
import com.campus.events.repository.*;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final PayoutRepository payouts;
    private final MongoTemplate mongo;
    private final AuditService audit;
    private final AuthService auth;
    private final NotificationService notifications;

    public User update(User me, ProfileUpdate p) {
        if (p.name() != null && !p.name().isBlank()) me.setName(p.name().trim());
        if (p.language() != null) me.setLanguage(p.language());
        if (p.currency() != null) me.setCurrency(p.currency());
        if (p.payoutAccount() != null) {
            me.setPayoutAccount(p.payoutAccount().isBlank() ? null : p.payoutAccount().trim());
            if (me.getPayoutAccount() != null) {
                for (Payout po : payouts.findByOrganizerIdOrderByCreatedAtDesc(me.getId())) {
                    if ("HELD".equals(po.getStatus())) { po.setStatus("RELEASED"); payouts.save(po); }
                }
            }
        }
        return users.save(me);
    }

    /** NFR-12 / SRS section 6: PII is erased on request, while transaction records are kept for 7 years (anonymised). */
    public void anonymize(User u, User actor, String reason) {
        String id = u.getId();
        u.setName("Deleted user");
        u.setEmail(null);
        u.setPhone(null);
        u.setPasswordHash(null);
        u.setPayoutAccount(null);
        u.setVerificationToken(null);
        u.setOtpCode(null);
        u.setResetToken(null);
        u.setDeleted(true);
        u.setStatus("SUSPENDED");
        users.save(u);
        mongo.updateMulti(Query.query(Criteria.where("ownerId").is(id)),
                new Update().set("ownerName", "Deleted user").set("ownerEmail", null), Ticket.class);
        mongo.updateMulti(Query.query(Criteria.where("userId").is(id)),
                new Update().set("userName", "Deleted user").set("userEmail", null), Order.class);
        audit.log(actor, "USER_DELETED", "userId=" + id + " " + reason);
    }

    public List<User> all() { return users.findAll().stream().filter(u -> !u.isDeleted()).toList(); }

    private User get(String id) { return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found")); }

    public User setStatus(String id, User admin, boolean suspend) {
        User u = get(id);
        if (u.getId().equals(admin.getId())) throw ApiException.badRequest("You cannot change your own status");
        u.setStatus(suspend ? "SUSPENDED" : "ACTIVE");
        users.save(u);
        audit.log(admin, suspend ? "USER_SUSPENDED" : "USER_ACTIVATED", "userId=" + id);
        return u;
    }

    public void delete(String id, User admin) {
        User u = get(id);
        if (u.getId().equals(admin.getId())) throw ApiException.badRequest("You cannot delete your own account here");
        anonymize(u, admin, "by admin");
    }

    public User verifyOrganizer(String id, User admin) {
        User u = get(id);
        if (u.getRole() != Role.ORGANIZER) throw ApiException.badRequest("Only organizers can be verified");
        u.setOrganizerVerified(true);
        users.save(u);
        audit.log(admin, "ORGANIZER_VERIFIED", "userId=" + id);
        notifications.notifyUser(u, "ACCOUNT", "Organizer account verified", "You can now publish events.");
        return u;
    }

    public User changeRole(String id, Role role, User admin) {
        User u = get(id);
        u.setRole(role);
        users.save(u);
        audit.log(admin, "ROLE_CHANGED", "userId=" + id + " role=" + role);
        return u;
    }

    public User adminCreate(AdminCreateUser r, User admin) {
        if (users.existsByEmailIgnoreCase(r.email())) throw ApiException.conflict("This email is already registered");
        User u = new User();
        u.setName(r.name());
        u.setEmail(r.email().toLowerCase());
        u.setPasswordHash(auth.hash(r.password()));
        u.setRole(r.role());
        u.setEmailVerified(true);
        u.setOrganizerVerified(r.role() == Role.ORGANIZER);
        u.setConsentAt(Instant.now());
        users.save(u);
        audit.log(admin, "USER_CREATED", "email=" + r.email() + " role=" + r.role());
        return u;
    }

    /** New users per day for the last 30 days (REQ-29 user growth). */
    public Map<String, Long> growth() {
        Map<String, Long> out = new TreeMap<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int i = 29; i >= 0; i--) out.put(today.minusDays(i).toString(), 0L);
        for (User u : users.findAll()) {
            String d = LocalDate.ofInstant(u.getCreatedAt(), ZoneOffset.UTC).toString();
            if (out.containsKey(d)) out.merge(d, 1L, Long::sum);
        }
        return out;
    }

    public long count() { return users.count(); }
}
