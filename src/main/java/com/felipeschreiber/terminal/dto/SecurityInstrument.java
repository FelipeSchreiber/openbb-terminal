package com.felipeschreiber.terminal.dto;

import java.util.List;

/**
 * Canonical instrument identity. Provider-specific tickers are deliberately
 * separated from stable identifiers so multiple venues/data vendors can map
 * to one instrument over time.
 */
public record SecurityInstrument(
        String instrumentId,
        String symbol,
        String name,
        String assetClass,
        String exchange,
        String currency,
        String country,
        String instrumentType,
        List<Identifier> identifiers,
        String dataSource) {

    public record Identifier(String type, String value) {}
}
