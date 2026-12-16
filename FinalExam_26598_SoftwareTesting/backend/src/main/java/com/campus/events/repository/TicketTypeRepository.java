package com.campus.events.repository;

import com.campus.events.model.TicketType;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface TicketTypeRepository extends MongoRepository<TicketType, String> {
    List<TicketType> findByEventId(String eventId);
    void deleteByEventId(String eventId);
}
