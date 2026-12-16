package com.campus.events.repository;

import com.campus.events.model.Payout;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface PayoutRepository extends MongoRepository<Payout, String> {
    List<Payout> findByOrganizerIdOrderByCreatedAtDesc(String organizerId);
    boolean existsByEventId(String eventId);
}
