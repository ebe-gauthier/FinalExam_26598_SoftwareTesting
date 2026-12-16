package com.campus.events.payment;

import com.campus.events.security.ApiException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Sandbox gateway used for development and testing. Test tokens:
 *   tok_visa / tok_mastercard / tok_momo / tok_paypal -> success
 *   tok_declined                                      -> card declined
 *   tok_insufficient                                  -> insufficient funds
 * Anything that looks like a raw card number is rejected.
 */
@Component
public class MockPaymentGateway implements PaymentGateway {
    private static final Set<String> METHODS = Set.of("CARD", "MOBILE_MONEY", "PAYPAL");
    private static final Pattern RAW_CARD = Pattern.compile("^\\d[\\d \\-]{11,}$");

    @Override
    public Result charge(String method, String token, BigDecimal amount, String currency, String orderId) {
        if (method == null || !METHODS.contains(method)) throw ApiException.badRequest("Unsupported payment method");
        if (token == null || token.isBlank()) throw ApiException.badRequest("Payment token is required");
        if (RAW_CARD.matcher(token).matches()) throw ApiException.badRequest("Raw card data is not accepted; use a payment token");
        return switch (token) {
            case "tok_declined" -> new Result(false, null, "Your card was declined");
            case "tok_insufficient" -> new Result(false, null, "Insufficient funds");
            case "tok_visa", "tok_mastercard", "tok_momo", "tok_paypal" ->
                    new Result(true, "ch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 18), "OK");
            default -> new Result(false, null, "Invalid payment token");
        };
    }

    @Override
    public Result refund(String reference, BigDecimal amount, String currency) {
        return new Result(true, "re_" + UUID.randomUUID().toString().replace("-", "").substring(0, 18), "OK");
    }
}
