package com.campus.events.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "events")
public class Event {
    @Id
    private String id;
    private String title;
    private String description;
    private String category;
    private String venue;
    /** City / area used by the location filter (REQ-10). */
    private String location;
    private Instant startTime;
    private Instant endTime;
    private String imageUrl;
    private int capacity;
    private String currency = "USD";
    /** Refunds are allowed until this many hours before the event starts (BR-3). */
    private int refundWindowHours = 48;

    @Indexed
    private String organizerId;
    private String organizerName;

    /** DRAFT, PUBLISHED, UNPUBLISHED, CANCELLED, SUSPENDED (REQ-9, BR-5). */
    @Indexed
    private String status = "DRAFT";

    /** NONE, DAILY, WEEKLY (REQ-7). Occurrences of one series share seriesId. */
    private String recurrence = "NONE";
    private String seriesId;
    private boolean reminderSent;
    private Instant createdAt = Instant.now();
}
