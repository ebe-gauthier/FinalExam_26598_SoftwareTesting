package com.campus.events.service;

import com.campus.events.config.AppProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for signed, rotatable QR codes (REQ-15, NFR-10). Test cases TC-TK-09, TC-CI-03, TC-CI-05, TC-SC-03. */
class QrServiceTest {
    private final QrService qr = new QrService(new AppProperties());

    @Test
    void signedPayloadRoundTrips() {
        String p = qr.payload("t1", 1);
        var parsed = qr.verify(p);
        assertTrue(parsed.isPresent());
        assertEquals("t1", parsed.get().ticketId());
        assertEquals(1, parsed.get().version());
    }

    @Test
    void tamperedTicketIdIsRejected() {
        String p = qr.payload("t1", 1).replace("t1", "t2");
        assertTrue(qr.verify(p).isEmpty());
    }

    @Test
    void forgedVersionIsRejected() {
        String p = qr.payload("t1", 1);
        String forged = p.replace(".1.", ".2.");
        assertTrue(qr.verify(forged).isEmpty());
    }

    @Test
    void garbageAndNullAreRejected() {
        assertTrue(qr.verify("hello").isEmpty());
        assertTrue(qr.verify(null).isEmpty());
        assertTrue(qr.verify("TK.a.b.c").isEmpty());
    }

    @Test
    void rotationProducesDifferentPayload() {
        assertNotEquals(qr.payload("t1", 1), qr.payload("t1", 2));
    }

    @Test
    void differentSecretCannotForge() {
        AppProperties other = new AppProperties();
        other.setQrSecret("another-secret-another-secret-another-secret");
        assertTrue(qr.verify(new QrService(other).payload("t1", 1)).isEmpty());
    }
}
