package com.campus.events.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "notifications")
public class NotificationLog {
    @Id
    private String id;
    @Indexed
    private String userId;
    private String recipient;
    /** CONFIRMATION, RECEIPT, REMINDER, CHANGE, CANCELLATION, ANNOUNCEMENT, WAITLIST, ACCOUNT, PAYOUT */
    private String type;
    /** EMAIL, SMS, PUSH */
    private String channel;
    private String subject;
    private String body;
    /** SENT, FAILED */
    @Indexed
    private String status = "SENT";
    private int attempts;
    private Instant createdAt = Instant.now();
}
