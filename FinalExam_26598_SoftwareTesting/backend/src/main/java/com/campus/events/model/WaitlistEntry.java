package com.campus.events.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "waitlist")
public class WaitlistEntry {
    @Id
    private String id;
    @Indexed
    private String eventId;
    private String userId;
    private String userEmail;
    private boolean notified;
    private Instant createdAt = Instant.now();
}
