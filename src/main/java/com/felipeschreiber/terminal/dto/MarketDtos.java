package com.felipeschreiber.terminal.dto;

import java.math.BigDecimal;
import lombok.Value;

public final class MarketDtos {
    private MarketDtos() {}

    @Value
    public static class SearchResult {
        String symbol;
        String name;
    }

    @Value
    public static class Quote {
        String symbol;
        String name;
        BigDecimal lastPrice;
        BigDecimal change;
        BigDecimal changePercent;
        BigDecimal previousClose;
        BigDecimal volume;
        BigDecimal marketCap;
        String timestamp;
        String marketStatus;
    }

    @Value
    public static class PricePoint {
        String date;
        BigDecimal close;
    }

    @Value
    public static class Profile {
        String name;
        String description;
        String sector;
        String industry;
        String exchange;
    }

    @Value
    public static class Income {
        String periodEnding;
        String fiscalPeriod;
        BigDecimal revenue;
        BigDecimal grossProfit;
        BigDecimal operatingIncome;
        BigDecimal netIncome;
    }

    @Value
    public static class NewsItem {
        String title;
        String date;
        String publisher;
        String url;
    }

    @Value
    public static class ApiError {
        String message;
    }
}
