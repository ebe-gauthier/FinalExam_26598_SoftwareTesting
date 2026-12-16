package com.campus.events.controller;

import com.campus.events.dto.EventView;
import com.campus.events.dto.Requests.*;
import com.campus.events.model.*;
import com.campus.events.security.Auth;
import com.campus.events.security.AuthInterceptor;
import com.campus.events.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {
    private final EventService events;
    private final TicketTypeService ticketTypes;
    private final ReportService reports;
    private final WaitlistService waitlist;

    // ---- public discovery (REQ-10) ----

    @GetMapping
    public List<EventView> search(@RequestParam(required = false) String q,
                                  @RequestParam(required = false) String category,
                                  @RequestParam(required = false) String location,
                                  @RequestParam(required = false) Instant from,
                                  @RequestParam(required = false) Instant to,
                                  @RequestParam(required = false) BigDecimal minPrice,
                                  @RequestParam(required = false) BigDecimal maxPrice) {
        return events.search(q, category, location, from, to, minPrice, maxPrice);
    }

    @GetMapping("/{id}")
    public EventView get(@PathVariable String id, @RequestAttribute(value = AuthInterceptor.USER_ATTR, required = false) User viewer) {
        return events.getVisible(id, viewer);
    }

    @GetMapping("/{id}/ticket-types")
    public List<TicketType> types(@PathVariable String id) { return ticketTypes.list(id); }

    // ---- organizer ----

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @GetMapping("/mine")
    public List<EventView> mine(@RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return events.mine(user); }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PostMapping
    public ResponseEntity<List<Event>> create(@Valid @RequestBody EventRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(events.create(r, user));
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PutMapping("/{id}")
    public Event update(@PathVariable String id, @Valid @RequestBody EventRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return events.update(id, r, user);
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PostMapping("/{id}/publish")
    public Event publish(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return events.publish(id, user); }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PostMapping("/{id}/unpublish")
    public Event unpublish(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return events.unpublish(id, user); }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PostMapping("/{id}/cancel")
    public Event cancel(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) { return events.cancel(id, user); }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PostMapping("/{id}/announcements")
    public Map<String, Object> announce(@PathVariable String id, @Valid @RequestBody Announcement a, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return Map.of("recipients", events.announce(id, a.subject(), a.message(), user));
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PostMapping("/{id}/ticket-types")
    public ResponseEntity<TicketType> addType(@PathVariable String id, @Valid @RequestBody TicketTypeRequest r, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketTypes.create(id, r, user));
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @PutMapping("/{id}/ticket-types/{typeId}")
    public TicketType updateType(@PathVariable String id, @PathVariable String typeId, @Valid @RequestBody TicketTypeRequest r,
                                 @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ticketTypes.update(id, typeId, r, user);
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @DeleteMapping("/{id}/ticket-types/{typeId}")
    public ResponseEntity<Void> deleteType(@PathVariable String id, @PathVariable String typeId, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        ticketTypes.delete(id, typeId, user);
        return ResponseEntity.noContent().build();
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @GetMapping("/{id}/report")
    public Map<String, Object> report(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return reports.eventReport(id, user);
    }

    @Auth({Role.ORGANIZER, Role.ADMIN})
    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable String id, @RequestParam(defaultValue = "csv") String format,
                                         @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        ReportService.ExportFile f = reports.export(id, format, user);
        return file(f);
    }

    static ResponseEntity<byte[]> file(ReportService.ExportFile f) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + f.filename() + "\"")
                .contentType(MediaType.parseMediaType(f.contentType()))
                .body(f.bytes());
    }

    // ---- attendee ----

    @Auth
    @PostMapping("/{id}/waitlist")
    public ResponseEntity<WaitlistEntry> join(@PathVariable String id, @RequestAttribute(AuthInterceptor.USER_ATTR) User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(waitlist.join(id, user));
    }
}
