package com.campus.events.repository;

import com.campus.events.model.PromoCode;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.time.Instant;

@Repository
public interface PromoCodeRepository extends MongoRepository<PromoCode, String> {
    Optional<PromoCode> findByCodeIgnoreCase(String code);
    List<PromoCode> findByCreatedBy(String createdBy);
}
