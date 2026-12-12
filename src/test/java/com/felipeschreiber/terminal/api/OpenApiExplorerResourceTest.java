package com.felipeschreiber.terminal.api;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.WebApplicationException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OpenApiExplorerResourceTest {
    private HttpServer server;
    private OpenApiExplorerResource resource;
    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicReference<String> lastRequest = new AtomicReference<>("");

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/openapi.json", exchange -> respond(exchange, 200, """
            {
              "openapi":"3.1.0",
              "paths":{
                "/v1/items/{id}":{
                  "get":{
                    "summary":"Get item",
                    "parameters":[
                      {"name":"id","in":"path","required":true,"schema":{"type":"integer"}},
                      {"name":"q","in":"query","required":false,"schema":{"type":"string"}}
                    ]
                  },
                  "post":{
                    "summary":"Create item",
                    "parameters":[{"name":"id","in":"path","required":true,"schema":{"type":"integer"}}],
                    "requestBody":{"required":true,"content":{"application/json":{"schema":{"type":"object"}}}}
                  }
                }
              }
            }
            """));
        server.createContext("/v1/items/42", exchange -> {
            lastRequest.set(exchange.getRequestMethod() + " " + exchange.getRequestURI()
                    + " " + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200, "{\"ok\":true}");
        });
        server.start();
        URI origin = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        resource = new OpenApiExplorerResource(mapper, origin, origin);
    }

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void catalogDiscoversDocumentedGetAndPostOperations() {
        JsonNode catalog = resource.catalog();
        JsonNode endpoints = catalog.path("endpoints");
        assertEquals(4, endpoints.size()); // two operations exposed by each configured service
        assertTrue(endpoints.toString().contains("/v1/items/{id}"));
        assertTrue(endpoints.toString().contains("GET"));
        assertTrue(endpoints.toString().contains("POST"));
    }

    @Test
    void querySubstitutesPathAndEncodesQueryParameters() throws Exception {
        JsonNode input = mapper.readTree("""
            {"service":"openbb","method":"GET","path":"/v1/items/{id}",
             "params":{"id":"42","q":"cash & carry"}}
            """);
        try (var response = resource.query(input)) {
            assertEquals(200, response.getStatus());
            assertTrue(response.readEntity(String.class).contains("\"ok\":true"));
        }
        assertTrue(lastRequest.get().startsWith("GET /v1/items/42?q=cash+%26+carry"));
    }

    @Test
    void queryForwardsJsonPostBody() throws Exception {
        JsonNode input = mapper.readTree("""
            {"service":"brazil","method":"POST","path":"/v1/items/{id}",
             "params":{"id":"42"},"body":{"ticker":"PETR4","limit":10}}
            """);
        try (var response = resource.query(input)) {
            assertEquals(200, response.getStatus());
        }
        assertTrue(lastRequest.get().startsWith("POST /v1/items/42 "));
        assertTrue(lastRequest.get().contains("\"ticker\":\"PETR4\""));
    }

    @Test
    void rejectsUnlistedOperationsAndUnknownParameters() throws Exception {
        JsonNode missingOperation = mapper.readTree(
                "{\"service\":\"openbb\",\"method\":\"DELETE\",\"path\":\"/v1/items/42\"}");
        assertThrows(BadRequestException.class, () -> resource.query(missingOperation));

        JsonNode unknownParameter = mapper.readTree(
                "{\"service\":\"openbb\",\"method\":\"GET\",\"path\":\"/v1/items/{id}\",\"params\":{\"id\":\"42\",\"admin\":\"true\"}}");
        assertThrows(BadRequestException.class, () -> resource.query(unknownParameter));
    }

    @Test
    void rejectsUntrustedServiceAndTraversalPaths() throws Exception {
        JsonNode untrustedService = mapper.readTree(
                "{\"service\":\"attacker\",\"method\":\"GET\",\"path\":\"/v1/items/42\"}");
        assertThrows(BadRequestException.class, () -> resource.query(untrustedService));

        JsonNode traversal = mapper.readTree(
                "{\"service\":\"openbb\",\"method\":\"GET\",\"path\":\"/../admin\"}");
        assertThrows(BadRequestException.class, () -> resource.query(traversal));
    }

    @Test
    void originRejectsCredentialsAndNonHttpSchemes() {
        assertThrows(IllegalArgumentException.class,
                () -> new OpenApiExplorerResource(mapper, URI.create("http://user:pass@localhost"), URI.create("http://localhost")));
        assertThrows(IllegalArgumentException.class,
                () -> new OpenApiExplorerResource(mapper, URI.create("file:///etc/passwd"), URI.create("http://localhost")));
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
