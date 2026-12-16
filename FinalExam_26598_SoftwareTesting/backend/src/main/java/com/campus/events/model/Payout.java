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
@Document(collection = "payouts")
public class Payout {
    @Id
    private String id;
    @Indexed(unique = true)
    private String eventId;
    private String eventTitle;
    @Indexed
    private String organizerId;
    private String currency;
    private BigDecimal grossSales = BigDecimal.ZERO;
    private BigDecimal refunds = BigDecimal.ZERO;
    /** Platform fees collected from buyers for this event (platform commission, REQ-31). */
    private BigDecimal commission = BigDecimal.ZERO;
    /** Amount settled to the organizer = grossSales - refunds. */
    private BigDecimal netPayout = BigDecimal.ZERO;
    /** RELEASED or HELD (no valid payout account) */
    private String status = "RELEASED";
    private String invoiceNumber;
    private Instant createdAt = Instant.now();
}
