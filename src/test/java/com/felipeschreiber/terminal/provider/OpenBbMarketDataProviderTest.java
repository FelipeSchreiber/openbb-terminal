package com.felipeschreiber.terminal.provider;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OpenBbMarketDataProviderTest {
    private HttpServer server;
    private OpenBbMarketDataProvider provider;
    private final AtomicReference<String> request = new AtomicReference<>();
    private String response;
    private int status;

    @BeforeEach
    void startServer() throws IOException {
        response = "{\"results\":[]}";
        status = 200;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            request.set(exchange.getRequestURI().toString());
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        provider = new OpenBbMarketDataProvider(HttpClient.newHttpClient(), new ObjectMapper(),
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "nasdaq");
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void mapsQuoteAndRetainsPercentageAsFraction() {
        response = """
                {"results":[{"symbol":"AAPL","name":"Apple",
                "last_price":123.45,"change_percent":-0.0087,"volume":1000}]}
                """;
        var quote = provider.quote("AAPL");
        assertEquals(new BigDecimal("123.45"), quote.getLastPrice());
        assertEquals(new BigDecimal("-0.0087"), quote.getChangePercent());
        assertNull(quote.getMarketCap());
        assertEquals("/api/v1/equity/price/quote?provider=nasdaq&symbol=AAPL", request.get());
    }

    @Test
    void escapesSearchQuery() {
        provider.search("A&B + C");
        assertEquals("/api/v1/equity/search?provider=nasdaq&query=A%26B+%2B+C", request.get());
    }

    @Test
    void surfacesUpstreamFailuresAndMalformedResults() {
        status = 503;
        assertTrue(assertThrows(ProviderException.class, () -> provider.quote("AAPL"))
                .getMessage().contains("HTTP 503"));
        status = 200;
        response = "{\"results\":{}}";
        assertTrue(assertThrows(ProviderException.class, () -> provider.quote("AAPL"))
                .getMessage().contains("invalid response"));
        response = "{\"results\":[]}";
        assertTrue(assertThrows(ProviderException.class, () -> provider.quote("AAPL"))
                .getMessage().contains("no quote"));
    }

    @Test
    void rejectsMisconfiguredBaseUrl() {
        assertThrows(IllegalArgumentException.class, () -> new OpenBbMarketDataProvider(
                HttpClient.newHttpClient(), new ObjectMapper(), URI.create("http://example.test/path"), "nasdaq"));
    }
}
