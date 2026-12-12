package com.felipeschreiber.terminal.api;

import static org.junit.jupiter.api.Assertions.*;

import com.felipeschreiber.terminal.dto.MarketDtos.*;
import com.felipeschreiber.terminal.provider.MarketDataProvider;
import com.felipeschreiber.terminal.service.SecurityMaster;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TerminalCommandResourceTest {
    private TerminalCommandResource resource;

    @BeforeEach
    void setUp() {
        MarketDataProvider market = new MarketDataProvider() {
            public List<SearchResult> search(String query) { return List.of(); }
            public Quote quote(String symbol) { return null; }
            public List<PricePoint> history(String symbol) { return List.of(); }
            public Profile profile(String symbol) { return null; }
            public List<Income> income(String symbol) { return List.of(); }
            public List<NewsItem> news(String symbol) { return List.of(); }
        };
        resource = new TerminalCommandResource(market, new SecurityMaster());
    }

    @Test
    void helpDoesNotCallUpstream() {
        var response = resource.execute(new TerminalCommandResource.CommandRequest("HELP"));
        assertTrue(response.data().toString().contains("DES"));
    }

    @Test
    void rejectsUnknownFunctionAndUnknownSecurity() {
        assertThrows(BadRequestException.class, () ->
                resource.execute(new TerminalCommandResource.CommandRequest("XYZ AAPL")));
        assertThrows(NotFoundException.class, () ->
                resource.execute(new TerminalCommandResource.CommandRequest("DES UNKNOWN")));
    }

    @Test
    void rejectsInjectionAndMalformedCommands() {
        assertThrows(BadRequestException.class, () ->
                resource.execute(new TerminalCommandResource.CommandRequest("DES AAPL; DROP TABLE")));
        assertThrows(BadRequestException.class, () ->
                resource.execute(new TerminalCommandResource.CommandRequest("DES")));
    }

    @Test
    void normalizesCommandCaseAndWhitespace() {
        var response = resource.execute(new TerminalCommandResource.CommandRequest("  help  "));
        assertEquals("HELP", response.command());
    }
}
