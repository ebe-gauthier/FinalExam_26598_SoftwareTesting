package com.campus.events.dto;

import com.campus.events.model.Event;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

/** An event plus derived sales information for list and detail pages. */
@Data
@AllArgsConstructor
public class EventView {
    @JsonUnwrapped
    private Event event;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private int ticketsAvailable;
    private boolean soldOut;
}
