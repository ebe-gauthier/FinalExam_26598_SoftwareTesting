package com.campus.events.payment;

import java.math.BigDecimal;

/**
 * Abstraction over the third-party payment gateway (Stripe, PayPal, mobile money; SRS 3.3, TBD-4).
 * Only tokens and references cross this interface - raw card data is never accepted or stored (NFR-8).
 */
public interface PaymentGateway {
    record Result(boolean success, String reference, String message) {}

    Result charge(String method, String token, BigDecimal amount, String currency, String orderId);

    Result refund(String reference, BigDecimal amount, String currency);
}
