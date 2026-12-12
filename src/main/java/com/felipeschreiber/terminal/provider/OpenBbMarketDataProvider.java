package com.felipeschreiber.terminal.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.felipeschreiber.terminal.dto.MarketDtos.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class OpenBbMarketDataProvider implements MarketDataProvider {
    private final HttpClient client;
    private final ObjectMapper mapper;
    private final URI baseUrl;
    private final String dataProvider;

    public OpenBbMarketDataProvider(HttpClient client, ObjectMapper mapper, URI baseUrl, String dataProvider) {
        if (!("http".equalsIgnoreCase(baseUrl.getScheme()) || "https".equalsIgnoreCase(baseUrl.getScheme()))
                || baseUrl.getHost() == null || baseUrl.getUserInfo() != null
                || baseUrl.getQuery() != null || baseUrl.getFragment() != null
                || !(baseUrl.getPath().isEmpty() || "/".equals(baseUrl.getPath()))) {
            throw new IllegalArgumentException("OPENBB_BASE_URL must be an HTTP(S) origin without credentials or path");
        }
        if (!dataProvider.matches("[a-zA-Z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid OPENBB_DATA_PROVIDER");
        }
        this.client = client;
        this.mapper = mapper;
        this.baseUrl = baseUrl;
        this.dataProvider = dataProvider;
    }

    @Override
    public List<SearchResult> search(String query) {
        return get("/api/v1/equity/search", "query", query, node ->
                new SearchResult(text(node, "symbol"), text(node, "name")), "");
    }

    @Override
    public Quote quote(String symbol) {
        return first(get("/api/v1/equity/price/quote", "symbol", symbol, node ->
                new Quote(text(node, "symbol"), text(node, "name"), number(node, "last_price"),
                        number(node, "change"), number(node, "change_percent"), number(node, "prev_close"),
                        number(node, "volume"), number(node, "market_cap"), text(node, "last_timestamp"),
                        text(node, "market_status")), ""), "quote");
    }

    @Override
    public List<PricePoint> history(String symbol) {
        return get("/api/v1/equity/price/historical", "symbol", symbol, node ->
                new PricePoint(text(node, "date"), number(node, "close")),
                "&start_date=" + LocalDate.now().minusMonths(6));
    }

    @Override
    public Profile profile(String symbol) {
        return first(get("/api/v1/equity/profile", "symbol", symbol, node ->
                new Profile(text(node, "name"), text(node, "long_description"), text(node, "sector"),
                        text(node, "industry"), text(node, "exchange")), ""), "profile");
    }

    @Override
    public List<Income> income(String symbol) {
        return get("/api/v1/equity/fundamental/income", "symbol", symbol, node ->
                new Income(text(node, "period_ending"), text(node, "fiscal_period"),
                        number(node, "revenue"), number(node, "gross_profit"),
                        number(node, "operating_income"), number(node, "net_income")), "&limit=4");
    }

    @Override
    public List<NewsItem> news(String symbol) {
        return get("/api/v1/news/company", "symbol", symbol, node ->
                new NewsItem(text(node, "title"), text(node, "date"), text(node, "publisher"),
                        text(node, "url")), "&limit=10");
    }

    private <T> List<T> get(String path, String key, String value, Function<JsonNode, T> convert, String extra) {
        String query = "?provider=" + encode(dataProvider) + "&" + key + "=" + encode(value) + extra;
        HttpRequest request = HttpRequest.newBuilder(baseUrl.resolve(path + query))
                .timeout(Duration.ofSeconds(30)).header("Accept", "application/json").GET().build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ProviderException("OpenBB returned HTTP " + response.statusCode() + " for " + path);
            }
            JsonNode body = mapper.readTree(response.body());
            if (body == null) {
                throw new ProviderException("OpenBB returned an empty response for " + path);
            }
            JsonNode results = body.path("results");
            if (!results.isArray()) {
                throw new ProviderException("OpenBB returned an invalid response for " + path);
            }
            List<T> items = new ArrayList<>();
            for (JsonNode node : results) {
                if (!node.isObject()) {
                    throw new ProviderException("OpenBB returned an invalid result for " + path);
                }
                items.add(convert.apply(node));
            }
            return items;
        } catch (IOException e) {
            throw new ProviderException("Cannot read data from OpenBB for " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ProviderException("OpenBB request interrupted for " + path, e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static BigDecimal number(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isNumber()) {
            throw new ProviderException("OpenBB returned a non-numeric " + field);
        }
        return value.decimalValue();
    }

    private static <T> T first(List<T> items, String kind) {
        if (items.isEmpty()) {
            throw new ProviderException("OpenBB returned no " + kind + " data");
        }
        return items.get(0);
    }
}
