package com.campus.events.repository;

import com.campus.events.model.WaitlistEntry;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface WaitlistEntryRepository extends MongoRepository<WaitlistEntry, String> {
    List<WaitlistEntry> findByEventIdAndNotifiedFalseOrderByCreatedAtAsc(String eventId);
    boolean existsByEventIdAndUserId(String eventId, String userId);
}
