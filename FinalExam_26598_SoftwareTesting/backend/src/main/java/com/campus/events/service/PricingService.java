package com.campus.events.service;

import com.campus.events.model.PromoCode;
import com.campus.events.model.TicketType;
import com.campus.events.security.ApiException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Pure pricing rules (REQ-13, BR-3). No I/O, so it is fully unit-testable. */
public final class PricingService {
    private PricingService() {}

    public record Item(TicketType type, int quantity) {}

    public record PricedLine(String ticketTypeId, String eventId, int quantity, BigDecimal unitPrice,
                             BigDecimal lineTotal, BigDecimal discount) {}

    public record Quote(List<PricedLine> lines, BigDecimal subtotal, BigDecimal discount,
                        BigDecimal platformFee, BigDecimal total) {}

    /** Unit price for a quantity, applying group pricing when the threshold is met. */
    public static BigDecimal unitPrice(TicketType t, int qty) {
        if (t.getGroupMinQty() != null && t.getGroupPrice() != null && qty >= t.getGroupMinQty()) {
            return t.getGroupPrice();
        }
        return t.getPrice();
    }

    /** Validates a promo code: must be active, inside its validity window and not exhausted. */
    public static void validatePromo(PromoCode p, Instant now) {
        if (p == null || !p.isActive()) throw ApiException.badRequest("This promo code is not valid");
        if (p.getValidFrom() != null && now.isBefore(p.getValidFrom())) throw ApiException.badRequest("This promo code is not active yet");
        if (p.getValidTo() != null && now.isAfter(p.getValidTo())) throw ApiException.badRequest("This promo code has expired");
        if (p.getMaxUses() > 0 && p.getUses() >= p.getMaxUses()) throw ApiException.badRequest("This promo code has reached its usage limit");
    }

    public static Quote quote(List<Item> items, PromoCode promo, BigDecimal feeRate) {
        List<PricedLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal eligible = BigDecimal.ZERO;
        for (Item it : items) {
            BigDecimal unit = unitPrice(it.type(), it.quantity());
            BigDecimal lineTotal = unit.multiply(BigDecimal.valueOf(it.quantity())).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            boolean applies = promo != null && (promo.getEventId() == null || promo.getEventId().equals(it.type().getEventId()));
            if (applies) eligible = eligible.add(lineTotal);
            lines.add(new PricedLine(it.type().getId(), it.type().getEventId(), it.quantity(), unit, lineTotal, BigDecimal.ZERO));
        }
        BigDecimal discount = BigDecimal.ZERO.setScale(2);
        if (promo != null && eligible.signum() > 0) {
            if (promo.getPercentOff() != null) {
                discount = eligible.multiply(promo.getPercentOff()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            } else if (promo.getAmountOff() != null) {
                discount = promo.getAmountOff().min(eligible);
            }
            discount = discount.min(eligible).setScale(2, RoundingMode.HALF_UP);
        }
        // spread the discount over eligible lines pro-rata so refunds can be calculated per ticket
        List<PricedLine> withDiscount = new ArrayList<>();
        BigDecimal allocated = BigDecimal.ZERO;
        int lastEligible = -1;
        for (int i = 0; i < lines.size(); i++) {
            PricedLine l = lines.get(i);
            boolean applies = promo != null && (promo.getEventId() == null || promo.getEventId().equals(l.eventId()));
            if (applies) lastEligible = i;
        }
        for (int i = 0; i < lines.size(); i++) {
            PricedLine l = lines.get(i);
            boolean applies = promo != null && (promo.getEventId() == null || promo.getEventId().equals(l.eventId()));
            BigDecimal share = BigDecimal.ZERO;
            if (applies && discount.signum() > 0) {
                share = (i == lastEligible)
                        ? discount.subtract(allocated)
                        : discount.multiply(l.lineTotal()).divide(eligible, 2, RoundingMode.HALF_UP);
                allocated = allocated.add(share);
            }
            withDiscount.add(new PricedLine(l.ticketTypeId(), l.eventId(), l.quantity(), l.unitPrice(), l.lineTotal(), share));
        }
        BigDecimal net = subtotal.subtract(discount);
        BigDecimal fee = net.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
        return new Quote(withDiscount, subtotal, discount, fee, net.add(fee));
    }
}
