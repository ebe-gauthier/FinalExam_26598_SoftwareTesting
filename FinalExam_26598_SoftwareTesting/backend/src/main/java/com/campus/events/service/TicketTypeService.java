package com.campus.events.service;

import com.campus.events.dto.Requests.TicketTypeRequest;
import com.campus.events.model.Event;
import com.campus.events.model.TicketType;
import com.campus.events.model.User;
import com.campus.events.repository.TicketTypeRepository;
import com.campus.events.security.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/** REQ-8: ticket types with price, quantity, sale window and per-user limit. */
@Service
@RequiredArgsConstructor
public class TicketTypeService {
    private final TicketTypeRepository types;
    private final EventService eventService;

    public List<TicketType> list(String eventId) { return types.findByEventId(eventId); }

    public TicketType create(String eventId, TicketTypeRequest r, User user) {
        Event ev = eventService.requireManaged(eventId, user);
        validate(r);
        int total = types.findByEventId(eventId).stream().mapToInt(TicketType::getQuantity).sum();
        if (total + r.quantity() > ev.getCapacity()) {
            throw ApiException.badRequest("Total ticket quantity (" + (total + r.quantity()) + ") would exceed the event capacity of " + ev.getCapacity());
        }
        TicketType t = new TicketType();
        t.setEventId(eventId);
        apply(t, r);
        t.setAvailable(r.quantity());
        return types.save(t);
    }

    public TicketType update(String eventId, String typeId, TicketTypeRequest r, User user) {
        Event ev = eventService.requireManaged(eventId, user);
        validate(r);
        TicketType t = types.findById(typeId).filter(x -> x.getEventId().equals(eventId))
                .orElseThrow(() -> ApiException.notFound("Ticket type not found"));
        int inUse = t.getQuantity() - t.getAvailable(); // sold + held
        if (r.quantity() < inUse) throw ApiException.badRequest("Quantity cannot be lower than the " + inUse + " tickets already sold or held");
        int total = types.findByEventId(eventId).stream().filter(x -> !x.getId().equals(typeId)).mapToInt(TicketType::getQuantity).sum();
        if (total + r.quantity() > ev.getCapacity()) {
            throw ApiException.badRequest("Total ticket quantity would exceed the event capacity of " + ev.getCapacity());
        }
        t.setAvailable(t.getAvailable() + (r.quantity() - t.getQuantity()));
        apply(t, r);
        return types.save(t);
    }

    public void delete(String eventId, String typeId, User user) {
        eventService.requireManaged(eventId, user);
        TicketType t = types.findById(typeId).filter(x -> x.getEventId().equals(eventId))
                .orElseThrow(() -> ApiException.notFound("Ticket type not found"));
        if (t.getAvailable() != t.getQuantity()) throw ApiException.conflict("Tickets of this type have been sold; it cannot be deleted");
        types.delete(t);
    }

    private void validate(TicketTypeRequest r) {
        if (r.saleStart() != null && r.saleEnd() != null && r.saleEnd().isBefore(r.saleStart())) {
            throw ApiException.badRequest("Sale end must not be before sale start");
        }
        if ((r.groupMinQty() == null) != (r.groupPrice() == null)) {
            throw ApiException.badRequest("Group pricing needs both a minimum quantity and a group price");
        }
        if (r.groupMinQty() != null && r.groupMinQty() < 2) throw ApiException.badRequest("Group minimum quantity must be at least 2");
        if (r.groupPrice() != null && r.groupPrice().compareTo(BigDecimal.ZERO) < 0) throw ApiException.badRequest("Group price cannot be negative");
        int limit = r.perUserLimit() == null ? 4 : r.perUserLimit();
        if (r.groupMinQty() != null && r.groupMinQty() > limit) {
            throw ApiException.badRequest("Group minimum quantity cannot exceed the per-user limit (the group price could never apply)");
        }
    }

    private void apply(TicketType t, TicketTypeRequest r) {
        t.setName(r.name().trim());
        t.setPrice(r.price());
        t.setQuantity(r.quantity());
        t.setSaleStart(r.saleStart());
        t.setSaleEnd(r.saleEnd());
        t.setPerUserLimit(r.perUserLimit() == null ? 4 : r.perUserLimit());
        t.setGroupMinQty(r.groupMinQty());
        t.setGroupPrice(r.groupPrice());
    }
}
