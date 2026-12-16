package com.campus.events.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** REQ-5 / NFR-11: audit trail for authentication events and privileged actions. */
@Data
@NoArgsConstructor
@Document(collection = "audit_logs")
public class AuditLog {
    @Id
    private String id;
    @Indexed
    private String userId;
    private String actor;
    private String action;
    private String detail;
    private String ip;
    private boolean success = true;
    @Indexed
    private Instant at = Instant.now();
}
