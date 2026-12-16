package com.campus.events.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "users")
public class User {
    @Id
    private String id;
    private String name;

    @Indexed(unique = true, sparse = true)
    private String email;
    @Indexed(unique = true, sparse = true)
    private String phone;

    @JsonIgnore
    private String passwordHash;

    private Role role = Role.ATTENDEE;
    private boolean emailVerified;
    private boolean phoneVerified;
    /** BR-1: only verified organizers may publish events. */
    private boolean organizerVerified;
    /** ACTIVE or SUSPENDED (REQ-4). */
    private String status = "ACTIVE";
    private String authProvider = "LOCAL";

    @JsonIgnore private String verificationToken;
    @JsonIgnore private String otpCode;
    @JsonIgnore private String resetToken;
    @JsonIgnore private Instant resetExpiry;

    /** NFR-12: consent capture. */
    private Instant consentAt;
    private String language = "en";
    private String currency = "USD";
    /** Organizer payout account (bank / mobile money), see SRS 2.7. */
    private String payoutAccount;
    private boolean deleted;
    private Instant createdAt = Instant.now();
}
