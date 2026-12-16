package com.campus.events.service;

import com.campus.events.config.AppProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;

/**
 * Signed, rotatable QR payloads (REQ-15, NFR-10).
 * Format: TK.{ticketId}.{version}.{signature}; the signature is HMAC-SHA256 over "ticketId:version".
 * Rotating a ticket increments its version, so a screenshot of the old code no longer validates.
 */
@Service
public class QrService {
    private final AppProperties props;

    public QrService(AppProperties props) { this.props = props; }

    public record Parsed(String ticketId, int version) {}

    public String payload(String ticketId, int version) {
        return "TK." + ticketId + "." + version + "." + sign(ticketId + ":" + version);
    }

    /** Returns empty when the payload is malformed or the signature does not match. */
    public Optional<Parsed> verify(String payload) {
        if (payload == null) return Optional.empty();
        String[] p = payload.trim().split("\\.");
        if (p.length != 4 || !p[0].equals("TK")) return Optional.empty();
        int version;
        try { version = Integer.parseInt(p[2]); } catch (NumberFormatException e) { return Optional.empty(); }
        String expected = sign(p[1] + ":" + version);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), p[3].getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        return Optional.of(new Parsed(p[1], version));
    }

    public String hash(String payload) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(d);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.getQrSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] full = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(full).substring(0, 22);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
