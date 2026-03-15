package com.stockanalyzer.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A detected candlestick pattern in recent sessions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatternResult {

    public enum Bias { BULLISH, BEARISH, NEUTRAL }

    private String name;         // e.g. "Bullish Engulfing"
    private Bias   bias;         // Pattern directional bias
    private String description;  // Human-readable explanation for the UI
    private int    candlesUsed;  // 1, 2, or 3 candle pattern
}
