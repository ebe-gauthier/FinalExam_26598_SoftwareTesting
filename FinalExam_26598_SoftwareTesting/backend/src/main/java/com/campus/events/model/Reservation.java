package com.campus.events.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Temporary ticket hold during checkout (REQ-17, glossary "Reservation Hold"). */
@Data
@NoArgsConstructor
@Document(collection = "reservations")
public class Reservation {
    @Id
    private String id;
    @Indexed
    private String userId;
    private List<Line> lines = new ArrayList<>();
    /** ACTIVE, CONSUMED, RELEASED */
    @Indexed
    private String status = "ACTIVE";
    private Instant createdAt = Instant.now();
    private Instant expiresAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Line {
        private String eventId;
        private String ticketTypeId;
        private int quantity;
    }
}
