package com.campus.events.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@Document(collection = "orders")
public class Order {
    @Id
    private String id;
    @Indexed
    private String userId;
    private String userName;
    private String userEmail;
    private List<Line> lines = new ArrayList<>();
    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal discount = BigDecimal.ZERO;
    /** Platform fee paid by the buyer; non-refundable unless the organizer cancels (BR-3). */
    private BigDecimal platformFee = BigDecimal.ZERO;
    private BigDecimal total = BigDecimal.ZERO;
    /** Event currency in which the amounts above are expressed. */
    private String currency = "USD";
    /** Currency the buyer was actually charged in, and the charged amount (multi-currency checkout). */
    private String chargeCurrency = "USD";
    private BigDecimal chargeAmount = BigDecimal.ZERO;
    private String promoCode;
    /** CARD, MOBILE_MONEY, PAYPAL */
    private String paymentMethod;
    /** Gateway token / transaction reference only. Raw card data is never stored (NFR-8). */
    private String paymentRef;
    /** PENDING, PAID, FAILED, PARTIALLY_REFUNDED, REFUNDED */
    @Indexed
    private String status = "PENDING";
    private BigDecimal refundedAmount = BigDecimal.ZERO;
    private Instant createdAt = Instant.now();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Line {
        private String eventId;
        private String eventTitle;
        private String ticketTypeId;
        private String ticketTypeName;
        private int quantity;
        private BigDecimal unitPrice;
        private BigDecimal lineTotal; // before discount
    }
}
