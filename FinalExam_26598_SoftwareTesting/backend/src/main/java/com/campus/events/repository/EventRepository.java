package com.campus.events.repository;

import com.campus.events.model.Event;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface EventRepository extends MongoRepository<Event, String> {
    List<Event> findByOrganizerId(String organizerId);
    List<Event> findByStatus(String status);
    List<Event> findBySeriesId(String seriesId);
}
