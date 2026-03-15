package com.stockanalyzer.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single OHLCV (Open, High, Low, Close, Volume) candlestick session.
 * Used for candlestick pattern detection and chart rendering.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandleData {

    /** Date string in "dd-MMM" format for chart labels (e.g. "15-Mar") */
    private String date;

    /** Unix epoch timestamp of this session */
    private long timestamp;

    private double open;
    private double high;
    private double low;
    private double close;
    private long volume;

    // ─── Derived helpers ──────────────────────────────────────────────────────

    /** True if close >= open (bullish / green candle) */
    public boolean isBullish() {
        return close >= open;
    }

    /** Body size = |close - open| */
    public double bodySize() {
        return Math.abs(close - open);
    }

    /** Total range = high - low */
    public double totalRange() {
        return high - low;
    }

    /** Upper wick = high - max(open, close) */
    public double upperWick() {
        return high - Math.max(open, close);
    }

    /** Lower wick = min(open, close) - low */
    public double lowerWick() {
        return Math.min(open, close) - low;
    }

    /** Body-to-range ratio (0.0–1.0); low value = Doji */
    public double bodyRatio() {
        return totalRange() == 0 ? 0 : bodySize() / totalRange();
    }
}
