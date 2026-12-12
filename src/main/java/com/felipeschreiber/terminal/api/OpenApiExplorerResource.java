package com.felipeschreiber.terminal.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Discovers the live OpenAPI schemas and safely proxies documented GET/POST
 * operations. Endpoint definitions are loaded on demand, not injected into an
 * LLM/system prompt, keeping the UI and agent context independent of API size.
 */
@Path("/api/explorer")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class OpenApiExplorerResource {
    private final ObjectMapper mapper;
    private final HttpClient client;
    private final Map<String, URI> services;

    @Inject
    public OpenApiExplorerResource(ObjectMapper mapper,
            @ConfigProperty(name = "openbb.base-url") URI openbb,
            @ConfigProperty(name = "brazil.api-url", defaultValue = "http://127.0.0.1:6901") URI brazil) {
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.services = Map.of("openbb", origin(openbb), "brazil", origin(brazil));
    }

    @GET
    @Path("/catalog")
    public JsonNode catalog() {
        var result = mapper.createObjectNode();
        var all = mapper.createArrayNode();
        services.forEach((name, base) -> {
            try {
                JsonNode schema = fetch(base.resolve("/openapi.json"));
                JsonNode paths = schema.path("paths");
                paths.fields().forEachRemaining(path -> path.getValue().fields().forEachRemaining(method -> {
                    String verb = method.getKey().toUpperCase(Locale.ROOT);
                    if (!Set.of("GET", "POST").contains(verb)) return;
                    JsonNode op = method.getValue();
                    var item = mapper.createObjectNode();
                    item.put("service", name);
                    item.put("method", verb);
                    item.put("path", path.getKey());
                    item.put("summary", op.path("summary").asText(path.getKey()));
                    item.set("parameters", op.path("parameters").isArray() ? op.path("parameters") : mapper.createArrayNode());
                    item.set("requestBody", op.path("requestBody"));
                    all.add(item);
                }));
            } catch (Exception e) {
                var item = mapper.createObjectNode();
                item.put("service", name);
                item.put("error", "OpenAPI schema unavailable: " + e.getMessage());
                all.add(item);
            }
        });
        result.set("endpoints", all);
        return result;
    }

    @POST
    @Path("/query")
    public Response query(JsonNode input) {
        String service = input.path("service").asText("");
        String method = input.path("method").asText("GET").toUpperCase(Locale.ROOT);
        String path = input.path("path").asText("");
        if (!services.containsKey(service) || !Set.of("GET", "POST").contains(method)
                || !path.startsWith("/") || path.startsWith("//") || path.contains("..")
                || path.contains("://") || path.contains("\\") || path.contains("#")) {
            throw new BadRequestException("Invalid service, method or API path");
        }
        try {
            URI base = services.get(service);
            JsonNode schema = fetch(base.resolve("/openapi.json"));
            JsonNode operation = schema.path("paths").path(path).path(method.toLowerCase(Locale.ROOT));
            if (operation.isMissingNode()) throw new BadRequestException("Operation is not present in the live OpenAPI schema");
            String targetPath = path;
            StringBuilder query = new StringBuilder();
            JsonNode params = input.path("params");
            if (params.isObject()) {
                Iterator<Map.Entry<String, JsonNode>> fields = params.fields();
                while (fields.hasNext()) {
                    var entry = fields.next();
                    String key = entry.getKey();
                    String value = entry.getValue().asText();
                    JsonNode definition = null;
                    for (JsonNode parameter : operation.path("parameters")) {
                        if (key.equals(parameter.path("name").asText())) { definition = parameter; break; }
                    }
                    if (definition == null) throw new BadRequestException("Unknown parameter: " + key);
                    if ("path".equals(definition.path("in").asText())) {
                        targetPath = targetPath.replace("{" + key + "}", encode(value));
                    } else if ("query".equals(definition.path("in").asText())) {
                        if (!query.isEmpty()) query.append('&');
                        query.append(encode(key)).append('=').append(encode(value));
                    }
                }
            }
            if (targetPath.contains("{") && targetPath.contains("}"))
                throw new BadRequestException("Missing required path parameter");
            String target = targetPath + (query.isEmpty() ? "" : "?" + query);
            HttpRequest.Builder request = HttpRequest.newBuilder(base.resolve(target))
                    .timeout(Duration.ofSeconds(60)).header("Accept", "application/json");
            if ("POST".equals(method)) {
                JsonNode body = input.path("body");
                request.header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body.isMissingNode() ? "{}" : mapper.writeValueAsString(body)));
            } else request.GET();
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return Response.status(response.statusCode()).entity(response.body())
                    .type(response.headers().firstValue("Content-Type").orElse(MediaType.APPLICATION_JSON)).build();
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new WebApplicationException("Upstream API request failed: " + e.getMessage(), Response.Status.BAD_GATEWAY);
        }
    }

    private JsonNode fetch(URI uri) throws Exception {
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json").GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300)
            throw new IllegalStateException("HTTP " + response.statusCode());
        return mapper.readTree(response.body());
    }

    private static URI origin(URI uri) {
        if (uri == null || !Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null)
            throw new IllegalArgumentException("API URL must be an HTTP(S) origin");
        return URI.create(uri.getScheme() + "://" + uri.getAuthority());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
