package com.campus.events.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Request payloads. Bean validation produces field-level errors (REQ-1, REQ-6, REQ-8). */
public final class Requests {
    private Requests() {}

    public record Register(
            @NotBlank(message = "Name is required") String name,
            @Email(message = "Enter a valid email address") String email,
            @Pattern(regexp = "^$|^\\+?[0-9]{8,15}$", message = "Enter a valid phone number") String phone,
            @NotBlank(message = "Password is required")
            @Size(min = 8, message = "Password must be at least 8 characters")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "Password must contain a letter and a digit") String password,
            String role,
            @AssertTrue(message = "You must accept the privacy policy") boolean consent,
            String language,
            String currency,
            String captchaToken) {}

    public record Login(@NotBlank(message = "Email or phone is required") String identifier,
                        @NotBlank(message = "Password is required") String password,
                        String captchaToken) {}

    public record Social(@NotBlank String provider, @NotBlank String providerToken,
                         @Email @NotBlank String email, @NotBlank String name) {}

    public record Forgot(@NotBlank String identifier) {}

    public record Reset(@NotBlank String token,
                        @Size(min = 8, message = "Password must be at least 8 characters")
                        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "Password must contain a letter and a digit") String password) {}

    public record Otp(@NotBlank String phone, @NotBlank String code) {}

    public record ProfileUpdate(String name, String language, String currency, String payoutAccount) {}

    public record AdminCreateUser(@NotBlank String name, @Email @NotBlank String email,
                                  @NotBlank @Size(min = 8) String password, @NotNull com.campus.events.model.Role role) {}

    public record EventRequest(
            @NotBlank(message = "Title is required") String title,
            @NotBlank(message = "Description is required") String description,
            @NotBlank(message = "Category is required") String category,
            @NotBlank(message = "Venue is required") String venue,
            @NotBlank(message = "Location is required") String location,
            @NotNull(message = "Start date/time is required") Instant startTime,
            Instant endTime,
            String imageUrl,
            @Min(value = 1, message = "Capacity must be at least 1") int capacity,
            String currency,
            Integer refundWindowHours,
            String recurrence,
            Integer occurrences) {}

    public record TicketTypeRequest(
            @NotBlank(message = "Name is required") String name,
            @NotNull(message = "Price is required") @DecimalMin(value = "0", message = "Price cannot be negative") BigDecimal price,
            @Min(value = 1, message = "Quantity must be at least 1") int quantity,
            Instant saleStart,
            Instant saleEnd,
            @Min(value = 1, message = "Per-user limit must be at least 1") Integer perUserLimit,
            Integer groupMinQty,
            BigDecimal groupPrice) {}

    public record PromoRequest(
            @NotBlank(message = "Code is required") String code,
            BigDecimal percentOff,
            BigDecimal amountOff,
            Instant validFrom,
            Instant validTo,
            Integer maxUses,
            String eventId) {}

    public record CartLine(@NotBlank String ticketTypeId, @Min(1) int quantity) {}

    public record QuoteRequest(@NotEmpty(message = "Cart is empty") List<@Valid CartLine> lines, String promoCode, String currency) {}

    public record ReserveRequest(@NotEmpty(message = "Cart is empty") List<@Valid CartLine> lines) {}

    public record CheckoutRequest(@NotBlank String reservationId, String promoCode,
                                  @NotBlank(message = "Payment method is required") String paymentMethod,
                                  @NotBlank(message = "Payment token is required") String paymentToken,
                                  String currency) {}

    public record Announcement(@NotBlank String subject, @NotBlank String message) {}

    public record ScanRequest(@NotBlank String payload, String eventId) {}

    public record ManualCheckIn(@NotBlank String eventId, String ticketId, String query) {}

    public record OfflineScan(@NotBlank String payload, Instant scannedAt) {}

    public record SyncRequest(@NotBlank String eventId, @NotNull List<OfflineScan> scans) {}
}
