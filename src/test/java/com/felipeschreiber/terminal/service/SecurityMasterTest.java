package com.felipeschreiber.terminal.service;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SecurityMasterTest {
    private final SecurityMaster master = new SecurityMaster();

    @Test
    void resolvesBrazilianAndUsInstrumentsWithStableIdentifiers() {
        var petr = master.resolve("petr4");
        assertNotNull(petr);
        assertEquals("BR-EQ-PETR4", petr.instrumentId());
        assertEquals("B3", petr.exchange());
        assertEquals("BRL", petr.currency());
        assertEquals("BRPETRACNPR6", petr.identifiers().getFirst().value());
        assertEquals("US-EQ-AAPL", master.resolve("AAPL").instrumentId());
    }

    @Test
    void searchesByTickerNameAndInternalId() {
        assertEquals("PETR4", master.search("petr").getFirst().symbol());
        assertEquals("AAPL", master.search("apple").getFirst().symbol());
        assertEquals("VALE3", master.search("BR-EQ-VALE3").getFirst().symbol());
    }

    @Test
    void rejectsUnknownAndMalformedTickers() {
        assertNull(master.resolve("../etc/passwd"));
        assertNull(master.resolve("NOTREAL"));
        assertTrue(master.search(" ").isEmpty());
        assertTrue(master.search("x".repeat(81)).isEmpty());
    }

    @Test
    void exposesImmutableReferenceSnapshot() {
        assertEquals(8, master.all().size());
        assertThrows(UnsupportedOperationException.class, () -> master.all().clear());
    }
}
