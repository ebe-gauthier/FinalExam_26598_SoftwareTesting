package com.campus.events.repository;

import com.campus.events.model.NotificationLog;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface NotificationLogRepository extends MongoRepository<NotificationLog, String> {
    List<NotificationLog> findByUserIdOrderByCreatedAtDesc(String userId);
    List<NotificationLog> findByStatusAndAttemptsLessThan(String status, int attempts);
}
