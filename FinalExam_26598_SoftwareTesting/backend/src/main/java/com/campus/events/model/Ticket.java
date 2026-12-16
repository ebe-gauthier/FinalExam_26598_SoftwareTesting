package com.campus.events.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "tickets")
public class Ticket {
    @Id
    private String id;
    @Indexed
    private String orderId;
    @Indexed
    private String eventId;
    private String eventTitle;
    private String ticketTypeId;
    private String ticketTypeName;
    @Indexed
    private String ownerId;
    private String ownerName;
    private String ownerEmail;
    /** Current QR version; incrementing it rotates the code and invalidates old screenshots (NFR-10). */
    private int qrVersion = 1;
    /** Amount paid for this ticket after discount, excluding platform fee. */
    private BigDecimal pricePaid = BigDecimal.ZERO;
    private BigDecimal feePaid = BigDecimal.ZERO;
    private String currency = "USD";
    /** VALID, CHECKED_IN, REFUNDED */
    @Indexed
    private String status = "VALID";
    private Instant checkedInAt;
    private String checkedInBy;
    private boolean offlineCheckIn;
    /** True when the platform fee was refunded too (organizer cancelled the event, BR-3). */
    private boolean feeRefunded;
    private Instant createdAt = Instant.now();
}
