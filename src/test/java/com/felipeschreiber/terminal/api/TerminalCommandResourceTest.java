package com.felipeschreiber.terminal.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.felipeschreiber.terminal.provider.MarketDataProvider;
import com.felipeschreiber.terminal.provider.MarketDataProviderFactory;
import com.felipeschreiber.terminal.service.SecurityMaster;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TerminalCommandResourceTest {
    private MarketDataProvider market;
    private TerminalCommandResource resource;

    @BeforeEach
    void setUp() {
        market = mock(MarketDataProvider.class);
        MarketDataProviderFactory factory = mock(MarketDataProviderFactory.class);
        when(factory.getProvider()).thenReturn(market);
        resource = new TerminalCommandResource(factory, new SecurityMaster());
    }

    @Test
    void helpDoesNotCallUpstream() {
        var response = resource.execute(new TerminalCommandResource.CommandRequest("HELP"));
        assertTrue(response.data().toString().contains("DES"));
        verifyNoInteractions(market);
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
}
