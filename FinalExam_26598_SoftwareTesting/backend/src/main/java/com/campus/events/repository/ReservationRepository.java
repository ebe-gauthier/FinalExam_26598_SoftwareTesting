package com.campus.events.repository;

import com.campus.events.model.Reservation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface ReservationRepository extends MongoRepository<Reservation, String> {
    List<Reservation> findByStatusAndExpiresAtBefore(String status, Instant time);
    List<Reservation> findByUserIdAndStatus(String userId, String status);
}
