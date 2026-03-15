package com.stockanalyzer.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Full analysis response returned by /api/analyze/{symbol}.
 * This is what the frontend JavaScript receives as JSON.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisResponse {

    // ─── Quote snapshot ───────────────────────────────────────────────────────
    private String symbol;
    private String companyName;
    private String exchange;
    private String sector;

    private double currentPrice;
    private double change;
    private double changePct;
    private double open;
    private double dayHigh;
    private double dayLow;
    private long   volume;
    private long   avgVolume;
    private double week52High;
    private double week52Low;
    private double peRatio;
    private double marketCapCr;

    // ─── Indicators ───────────────────────────────────────────────────────────
    private IndicatorResult indicators;

    // ─── Patterns ─────────────────────────────────────────────────────────────
    private List<PatternResult> patterns;

    // ─── Signal score ─────────────────────────────────────────────────────────
    private int    signalScore;         // 0–100
    private String signalLabel;         // STRONG BUY / BUY / HOLD / SELL / STRONG SELL
    private String signalColor;         // hex color for UI

    // ─── Sub-scores for the score breakdown panel ─────────────────────────────
    private int    scoreRsi;
    private int    scoreMacd;
    private int    scoreTrend;
    private int    scoreRange;
    private int    scoreVolume;

    // ─── Key levels ───────────────────────────────────────────────────────────
    private double supportLevel;
    private double resistanceLevel;

    // ─── Swing trade narrative ────────────────────────────────────────────────
    private String analysisText;

    // ─── Chart data arrays (oldest-first, for Chart.js / canvas rendering) ────
    private List<CandleData> candles;
    private List<String>     chartLabels;
}
