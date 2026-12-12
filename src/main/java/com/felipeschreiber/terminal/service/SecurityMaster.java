package com.felipeschreiber.terminal.service;

import com.felipeschreiber.terminal.dto.SecurityInstrument;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Starter security master with stable internal IDs and external identifiers.
 * Production deployments should replace the seed with a governed reference
 * data feed and persistent history, not mutate these records ad hoc.
 */
@ApplicationScoped
public class SecurityMaster {
    private static final Pattern SYMBOL = Pattern.compile("[A-Z0-9][A-Z0-9.\\-^=]{0,19}");
    private final Map<String, SecurityInstrument> bySymbol;

    public SecurityMaster() {
        List<SecurityInstrument> seed = List.of(
            equity("BR-EQ-PETR4", "PETR4", "Petroleo Brasileiro SA - Petrobras", "B3", "BRL", "BR", "ISIN", "BRPETRACNPR6"),
            equity("BR-EQ-VALE3", "VALE3", "Vale SA", "B3", "BRL", "BR", "ISIN", "BRVALEACNOR0"),
            equity("BR-EQ-ITUB4", "ITUB4", "Itau Unibanco Holding SA", "B3", "BRL", "BR", "ISIN", "BRITUBACNPR1"),
            new SecurityInstrument("BR-ETF-BOVA11", "BOVA11", "iShares Ibovespa Fundo de Indice", "ETF", "B3", "BRL", "BR", "ETF",
                    List.of(new SecurityInstrument.Identifier("CVM_CNPJ", "10.406.511/0001-61")), "seed-reference"),
            new SecurityInstrument("BR-FI-DI1F27", "DI1F27", "Futuro de DI - Jan/2027", "DERIVATIVE", "B3", "BRL", "BR", "INTEREST_RATE_FUTURE",
                    List.of(new SecurityInstrument.Identifier("B3_TICKER", "DI1F27")), "seed-reference"),
            equity("US-EQ-AAPL", "AAPL", "Apple Inc.", "NASDAQ", "USD", "US", "FIGI", "BBG000B9XRY4"),
            equity("US-EQ-MSFT", "MSFT", "Microsoft Corporation", "NASDAQ", "USD", "US", "FIGI", "BBG000BPH459"),
            equity("US-EQ-SPY", "SPY", "SPDR S&P 500 ETF Trust", "NYSE Arca", "USD", "US", "FIGI", "BBG000BDTBL9")
        );
        Map<String, SecurityInstrument> map = new LinkedHashMap<>();
        seed.forEach(item -> map.put(item.symbol(), item));
        bySymbol = Collections.unmodifiableMap(map);
    }

    private static SecurityInstrument equity(String id, String symbol, String name, String exchange,
            String currency, String country, String identifierType, String identifier) {
        return new SecurityInstrument(id, symbol, name, "EQUITY", exchange, currency, country, "COMMON_STOCK",
                List.of(new SecurityInstrument.Identifier(identifierType, identifier)), "seed-reference");
    }

    public List<SecurityInstrument> search(String query) {
        if (query == null || query.isBlank() || query.length() > 80) return List.of();
        String needle = query.trim().toUpperCase(Locale.ROOT);
        return bySymbol.values().stream()
                .filter(item -> item.symbol().contains(needle) || item.name().toUpperCase(Locale.ROOT).contains(needle)
                        || item.instrumentId().contains(needle))
                .toList();
    }

    public SecurityInstrument resolve(String symbol) {
        if (symbol == null || !SYMBOL.matcher(symbol.toUpperCase(Locale.ROOT)).matches()) return null;
        return bySymbol.get(symbol.toUpperCase(Locale.ROOT));
    }

    public List<SecurityInstrument> all() {
        return List.copyOf(bySymbol.values());
    }
}
