package com.felipeschreiber.terminal.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class MarketDataProviderFactory {
    private final MarketDataProvider provider;

    @Inject
    public MarketDataProviderFactory(
            ObjectMapper mapper,
            @ConfigProperty(name = "market.provider") String providerName,
            @ConfigProperty(name = "openbb.base-url") URI baseUrl,
            @ConfigProperty(name = "openbb.data-provider") String dataProvider) {
        if (!"openbb".equalsIgnoreCase(providerName)) {
            throw new IllegalArgumentException("Unsupported market provider: " + providerName);
        }
        this.provider = new OpenBbMarketDataProvider(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                mapper, baseUrl, dataProvider);
    }

    public MarketDataProvider getProvider() {
        return provider;
    }
}
