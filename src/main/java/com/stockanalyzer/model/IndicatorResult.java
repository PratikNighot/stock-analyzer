package com.stockanalyzer.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Result container for all computed technical indicators.
 * All arrays are oldest-first and aligned with the candle list.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IndicatorResult {

    // ─── RSI (14-period Wilder's smoothing) ───────────────────────────────────
    private double        rsiCurrent;      // Latest RSI value (0–100)
    private List<Double>  rsiSeries;       // RSI history for sparkline chart

    // ─── MACD (12, 26, 9 standard settings) ──────────────────────────────────
    private double        macdLine;        // Latest MACD line value
    private double        signalLine;      // Latest Signal line value
    private double        macdHistogram;   // macdLine - signalLine
    private boolean       macdBullish;     // macdLine > signalLine
    private boolean       macdCrossover;   // Fresh bullish/bearish cross in last bar
    private List<Double>  macdSeries;      // MACD line history
    private List<Double>  signalSeries;    // Signal line history
    private List<Double>  histogramSeries; // Histogram history

    // ─── Moving Averages ──────────────────────────────────────────────────────
    private double        sma20;           // 20-period Simple Moving Average
    private double        sma50;           // 50-period Simple Moving Average
    private double        ema20;           // 20-period Exponential MA
    private List<Double>  sma20Series;     // SMA-20 history aligned with candles

    // ─── Bollinger Bands (20-period, ±2 std dev) ─────────────────────────────
    private double        bbUpper;
    private double        bbMiddle;
    private double        bbLower;
    private double        bbPct;           // 0=at lower band, 100=at upper band
    private List<Double>  bbUpperSeries;
    private List<Double>  bbLowerSeries;

    // ─── Volume analysis ──────────────────────────────────────────────────────
    private double        volumeRatio;     // current volume / avg volume
    private boolean       highVolume;      // volumeRatio > 1.2

    // ─── 52-week position ─────────────────────────────────────────────────────
    private double        rangePosition;   // 0–100% from 52W low to 52W high
}
