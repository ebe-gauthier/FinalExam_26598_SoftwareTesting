package com.campus.events.service;

import com.campus.events.dto.Requests.PromoRequest;
import com.campus.events.model.PromoCode;
import com.campus.events.model.Role;
import com.campus.events.model.User;
import com.campus.events.repository.PromoCodeRepository;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PromoService {
    private final PromoCodeRepository repo;
    private final EventService eventService;
    private final MongoTemplate mongo;

    public PromoCode create(PromoRequest r, User user) {
        boolean pct = r.percentOff() != null, amt = r.amountOff() != null;
        if (pct == amt) throw ApiException.badRequest("Provide either a percentage or a fixed amount discount");
        if (pct && (r.percentOff().signum() <= 0 || r.percentOff().compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw ApiException.badRequest("Percentage must be between 0 and 100");
        }
        if (amt && r.amountOff().signum() <= 0) throw ApiException.badRequest("Amount must be positive");
        if (r.validFrom() != null && r.validTo() != null && r.validTo().isBefore(r.validFrom())) {
            throw ApiException.badRequest("Valid-to must not be before valid-from");
        }
        if (r.eventId() != null && !r.eventId().isBlank()) eventService.requireManaged(r.eventId(), user);
        String code = r.code().trim().toUpperCase();
        if (repo.findByCodeIgnoreCase(code).isPresent()) throw ApiException.conflict("This promo code already exists");
        PromoCode p = new PromoCode();
        p.setCode(code);
        p.setPercentOff(r.percentOff());
        p.setAmountOff(r.amountOff());
        p.setValidFrom(r.validFrom());
        p.setValidTo(r.validTo());
        p.setMaxUses(r.maxUses() == null ? 0 : r.maxUses());
        p.setEventId(r.eventId() == null || r.eventId().isBlank() ? null : r.eventId());
        p.setCreatedBy(user.getId());
        return repo.save(p);
    }

    public List<PromoCode> mine(User user) {
        return user.getRole() == Role.ADMIN ? repo.findAll() : repo.findByCreatedBy(user.getId());
    }

    public void deactivate(String id, User user) {
        PromoCode p = repo.findById(id).orElseThrow(() -> ApiException.notFound("Promo code not found"));
        if (user.getRole() != Role.ADMIN && !user.getId().equals(p.getCreatedBy())) throw ApiException.forbidden("Not your promo code");
        p.setActive(false);
        repo.save(p);
    }

    /** Finds and validates a code; blank code returns null. Throws a clear message when invalid or expired (REQ-13). */
    public PromoCode resolve(String code) {
        if (code == null || code.isBlank()) return null;
        PromoCode p = repo.findByCodeIgnoreCase(code.trim()).orElseThrow(() -> ApiException.badRequest("This promo code is not valid"));
        PricingService.validatePromo(p, Instant.now());
        return p;
    }

    /** Atomically counts a use; fails if the limit was reached in the meantime. */
    public boolean consume(PromoCode p) {
        Criteria c = Criteria.where("id").is(p.getId());
        if (p.getMaxUses() > 0) c = c.and("uses").lt(p.getMaxUses());
        return mongo.updateFirst(Query.query(c), new Update().inc("uses", 1), PromoCode.class).getModifiedCount() == 1;
    }
}
