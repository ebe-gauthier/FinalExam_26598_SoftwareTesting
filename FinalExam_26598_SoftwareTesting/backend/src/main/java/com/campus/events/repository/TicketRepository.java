package com.campus.events.repository;

import com.campus.events.model.Ticket;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface TicketRepository extends MongoRepository<Ticket, String> {
    List<Ticket> findByOwnerIdOrderByCreatedAtDesc(String ownerId);
    List<Ticket> findByOrderId(String orderId);
    List<Ticket> findByEventId(String eventId);
    long countByOwnerIdAndTicketTypeIdAndStatusIn(String ownerId, String ticketTypeId, Collection<String> statuses);
    long countByEventIdAndStatusIn(String eventId, Collection<String> statuses);
    List<Ticket> findByEventIdAndStatusIn(String eventId, Collection<String> statuses);
}
