package com.campus.events.dto;

import com.campus.events.model.Ticket;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;

/** A ticket with its current signed QR payload and event info for the wallet screen. */
@Data
@AllArgsConstructor
public class TicketView {
    @JsonUnwrapped
    private Ticket ticket;
    private String qrPayload;
    private Instant eventStart;
    private String venue;
    private String eventStatus;
}
