package com.stockanalyzer.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Core stock quote data fetched from Yahoo Finance.
 * Contains both the live quote fields and the historical OHLCV list.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockData {

    private String symbol;           // e.g. "RELIANCE"
    private String yahooSymbol;      // e.g. "RELIANCE.NS"
    private String companyName;
    private String exchange;         // NSE or BSE
    private String sector;
    private String currency;

    // ─── Live quote ───────────────────────────────────────────────────────────
    private double currentPrice;
    private double previousClose;
    private double change;           // currentPrice - previousClose
    private double changePct;        // (change / previousClose) * 100
    private double open;
    private double dayHigh;
    private double dayLow;
    private long   volume;
    private long   avgVolume;

    // ─── Fundamentals ─────────────────────────────────────────────────────────
    private double week52High;
    private double week52Low;
    private double peRatio;
    private double pbRatio;
    private double dividendYield;
    private double marketCapCr;      // Market cap in Crore INR

    // ─── Historical OHLCV (last ~90 trading days, oldest first) ───────────────
    private List<CandleData> candles;

    /** Convenience: close prices list extracted from candles */
    public List<Double> getCloses() {
        if (candles == null) return List.of();
        return candles.stream().map(CandleData::getClose).toList();
    }
}
