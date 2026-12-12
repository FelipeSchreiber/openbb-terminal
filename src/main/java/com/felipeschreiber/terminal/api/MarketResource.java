package com.felipeschreiber.terminal.api;

import com.felipeschreiber.terminal.dto.MarketDtos.*;
import com.felipeschreiber.terminal.provider.MarketDataProvider;
import com.felipeschreiber.terminal.provider.MarketDataProviderFactory;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.Locale;

@Path("/api")
@Produces(MediaType.APPLICATION_JSON)
public class MarketResource {
    private final MarketDataProvider provider;

    public MarketResource(MarketDataProviderFactory factory) {
        this.provider = factory.getProvider();
    }

    @GET
    @Path("/search")
    public List<SearchResult> search(@QueryParam("q") String query) {
        if (query == null || query.isBlank() || query.length() > 80) {
            throw new BadRequestException("Search query must contain 1 to 80 characters");
        }
        return provider.search(query.trim());
    }

    @GET
    @Path("/quote/{symbol}")
    public Quote quote(@PathParam("symbol") String symbol) {
        return provider.quote(symbol(symbol));
    }

    @GET
    @Path("/history/{symbol}")
    public List<PricePoint> history(@PathParam("symbol") String symbol) {
        return provider.history(symbol(symbol));
    }

    @GET
    @Path("/profile/{symbol}")
    public Profile profile(@PathParam("symbol") String symbol) {
        return provider.profile(symbol(symbol));
    }

    @GET
    @Path("/income/{symbol}")
    public List<Income> income(@PathParam("symbol") String symbol) {
        return provider.income(symbol(symbol));
    }

    @GET
    @Path("/news/{symbol}")
    public List<NewsItem> news(@PathParam("symbol") String symbol) {
        return provider.news(symbol(symbol));
    }

    private static String symbol(String value) {
        if (value == null || !value.matches("[A-Za-z0-9][A-Za-z0-9.\\-^=]{0,19}")) {
            throw new BadRequestException("Invalid symbol");
        }
        return value.toUpperCase(Locale.ROOT);
    }
}
