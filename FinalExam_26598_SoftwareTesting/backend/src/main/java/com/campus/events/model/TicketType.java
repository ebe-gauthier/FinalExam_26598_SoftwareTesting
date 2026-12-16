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
@Document(collection = "ticket_types")
public class TicketType {
    @Id
    private String id;
    @Indexed
    private String eventId;
    private String name;
    private BigDecimal price = BigDecimal.ZERO;
    private int quantity;
    /**
     * Tickets still sellable = quantity - sold - currently held.
     * Updated only with atomic conditional Mongo updates, so it can never go below zero (NFR-5).
     */
    private int available;
    private Instant saleStart;
    private Instant saleEnd;
    /** BR-2: maximum tickets one user may buy of this type. */
    private int perUserLimit = 4;
    /** Optional group pricing (REQ-13). */
    private Integer groupMinQty;
    private BigDecimal groupPrice;
}
