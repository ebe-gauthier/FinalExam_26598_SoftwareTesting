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
@Document(collection = "promo_codes")
public class PromoCode {
    @Id
    private String id;
    @Indexed(unique = true)
    private String code;
    /** Percentage discount, e.g. 10 for 10%. Either percentOff or amountOff is used. */
    private BigDecimal percentOff;
    private BigDecimal amountOff;
    private Instant validFrom;
    private Instant validTo;
    private int maxUses = 0; // 0 = unlimited
    private int uses;
    /** Optional: restrict to one event. */
    private String eventId;
    private String createdBy;
    private boolean active = true;
}
