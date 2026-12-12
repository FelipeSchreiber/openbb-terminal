package com.felipeschreiber.terminal.provider;

import com.felipeschreiber.terminal.dto.MarketDtos.*;
import java.util.List;

public interface MarketDataProvider {
    List<SearchResult> search(String query);
    Quote quote(String symbol);
    List<PricePoint> history(String symbol);
    Profile profile(String symbol);
    List<Income> income(String symbol);
    List<NewsItem> news(String symbol);
}
