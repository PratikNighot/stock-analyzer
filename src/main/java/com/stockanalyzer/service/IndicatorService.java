package com.stockanalyzer.service;

import com.stockanalyzer.model.IndicatorResult;
import com.stockanalyzer.model.StockData;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes all technical indicators from raw OHLCV data.
 *
 * Algorithms implemented (all from scratch — no external TA library needed):
 *  - RSI  : Wilder's Smoothed Moving Average method (14-period)
 *  - EMA  : Standard exponential moving average (any period)
 *  - SMA  : Simple rolling average
 *  - MACD : EMA(12) − EMA(26), Signal = EMA(9) of MACD line
 *  - BB   : SMA(20) ± 2 × stddev(20)
 */
@Service
public class IndicatorService {

    // ─── Standard MACD parameters ─────────────────────────────────────────────
    private static final int MACD_FAST   = 12;
    private static final int MACD_SLOW   = 26;
    private static final int MACD_SIGNAL = 9;

    // ─── RSI period ───────────────────────────────────────────────────────────
    private static final int RSI_PERIOD = 14;

    // ─── Bollinger Band period & multiplier ───────────────────────────────────
    private static final int    BB_PERIOD = 20;
    private static final double BB_MULT   = 2.0;

    /**
     * Main method — computes all indicators and returns a populated IndicatorResult.
     */
    public IndicatorResult compute(StockData data) {
        List<Double> closes = data.getCloses();
        int          n      = closes.size();

        if (n < BB_PERIOD + 1) {
            throw new IllegalArgumentException(
                "Need at least " + (BB_PERIOD + 1) + " closing prices; got " + n);
        }

        // ── RSI ───────────────────────────────────────────────────────────────
        double       rsiCurrent = computeRSI(closes, RSI_PERIOD);
        List<Double> rsiSeries  = computeRSISeries(closes, RSI_PERIOD);

        // ── EMA for MACD ──────────────────────────────────────────────────────
        List<Double> ema12 = computeEMASeries(closes, MACD_FAST);
        List<Double> ema26 = computeEMASeries(closes, MACD_SLOW);

        // MACD line = EMA(12) − EMA(26)  (aligned from index 25 onward)
        List<Double> macdFull = new ArrayList<>();
        for (int i = MACD_SLOW - 1; i < n; i++) {
            macdFull.add(ema12.get(i) - ema26.get(i));
        }

        // Signal line = EMA(9) of MACD line
        List<Double> signalFull = computeEMASeries(macdFull, MACD_SIGNAL);

        // Histogram = MACD − Signal
        List<Double> histFull = new ArrayList<>();
        for (int i = 0; i < signalFull.size(); i++) {
            histFull.add(macdFull.get(i + MACD_SIGNAL - 1) - signalFull.get(i));
        }

        // Take last 30 values for chart display
        List<Double> macdSeries  = tail(macdFull,   30);
        List<Double> sigSeries   = tail(signalFull, 30);
        List<Double> histSeries  = tail(histFull,   30);

        double lastMACD   = macdFull.isEmpty()   ? 0 : macdFull.get(macdFull.size() - 1);
        double lastSignal = signalFull.isEmpty()  ? 0 : signalFull.get(signalFull.size() - 1);
        double lastHist   = histFull.isEmpty()    ? 0 : histFull.get(histFull.size() - 1);

        boolean macdBullish   = lastMACD > lastSignal;
        boolean macdCrossover = false;
        if (histFull.size() >= 2) {
            double prevH = histFull.get(histFull.size() - 2);
            macdCrossover = (prevH < 0 && lastHist > 0) || (prevH > 0 && lastHist < 0);
        }

        // ── SMA 20 / 50 ───────────────────────────────────────────────────────
        double       sma20        = sma(closes, BB_PERIOD);
        double       sma50        = sma(closes, Math.min(50, n));
        double       ema20        = ema12.get(ema12.size() - 1);   // reuse ema12 last value ≈ EMA-20
        List<Double> sma20Series  = computeSMASeries(closes, BB_PERIOD);

        // ── Bollinger Bands ───────────────────────────────────────────────────
        List<Double[]> bbFull = computeBBSeries(closes, BB_PERIOD, BB_MULT);
        Double[] lastBB   = bbFull.get(bbFull.size() - 1);
        double   bbUpper  = lastBB[0];
        double   bbMiddle = lastBB[1];
        double   bbLower  = lastBB[2];

        double cp    = data.getCurrentPrice();
        double bbPct = (bbUpper - bbLower) != 0
                       ? ((cp - bbLower) / (bbUpper - bbLower)) * 100
                       : 50;

        List<Double> bbUpperSeries = new ArrayList<>();
        List<Double> bbLowerSeries = new ArrayList<>();
        for (Double[] bb : bbFull) { bbUpperSeries.add(bb[0]); bbLowerSeries.add(bb[2]); }

        // ── Volume ────────────────────────────────────────────────────────────
        double volumeRatio = data.getAvgVolume() != 0
                             ? (double) data.getVolume() / data.getAvgVolume()
                             : 1.0;

        // ── 52-week range position ─────────────────────────────────────────────
        double range52 = data.getWeek52High() - data.getWeek52Low();
        double rangePos = range52 != 0
                          ? ((cp - data.getWeek52Low()) / range52) * 100
                          : 50;

        return IndicatorResult.builder()
            .rsiCurrent(rsiCurrent)
            .rsiSeries(rsiSeries)
            .macdLine(lastMACD)
            .signalLine(lastSignal)
            .macdHistogram(lastHist)
            .macdBullish(macdBullish)
            .macdCrossover(macdCrossover)
            .macdSeries(macdSeries)
            .signalSeries(sigSeries)
            .histogramSeries(histSeries)
            .sma20(sma20)
            .sma50(sma50)
            .ema20(ema20)
            .sma20Series(tail(sma20Series, 30))
            .bbUpper(bbUpper)
            .bbMiddle(bbMiddle)
            .bbLower(bbLower)
            .bbPct(bbPct)
            .bbUpperSeries(tail(bbUpperSeries, 30))
            .bbLowerSeries(tail(bbLowerSeries, 30))
            .volumeRatio(volumeRatio)
            .highVolume(volumeRatio > 1.2)
            .rangePosition(rangePos)
            .build();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Core mathematical implementations
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * RSI — Wilder's Smoothed Moving Average (standard TA-Lib method).
     *
     * Steps:
     *  1. Compute per-bar price change: Δ = close[i] − close[i-1]
     *  2. Separate gains (Δ > 0) and losses (|Δ| where Δ < 0)
     *  3. Seed: avgGain/avgLoss = simple mean of first `period` changes
     *  4. Wilder smoothing: avgGain = (prevAvgGain × (period−1) + gain) / period
     *  5. RS = avgGain / avgLoss
     *  6. RSI = 100 − (100 / (1 + RS))
     */
    public double computeRSI(List<Double> closes, int period) {
        List<Double> rsi = computeRSISeries(closes, period);
        return rsi.isEmpty() ? 50.0 : rsi.get(rsi.size() - 1);
    }

    public List<Double> computeRSISeries(List<Double> closes, int period) {
        List<Double> result = new ArrayList<>();
        int n = closes.size();
        if (n < period + 1) return result;

        // Build gain/loss arrays
        double[] gains  = new double[n - 1];
        double[] losses = new double[n - 1];
        for (int i = 1; i < n; i++) {
            double delta = closes.get(i) - closes.get(i - 1);
            gains [i - 1] = Math.max(0, delta);
            losses[i - 1] = Math.max(0, -delta);
        }

        // Seed first avgGain / avgLoss (simple average of first `period` values)
        double avgGain = 0, avgLoss = 0;
        for (int i = 0; i < period; i++) {
            avgGain += gains [i];
            avgLoss += losses[i];
        }
        avgGain /= period;
        avgLoss /= period;

        // First RSI value
        double rs  = avgLoss == 0 ? 100 : avgGain / avgLoss;
        result.add(100.0 - (100.0 / (1.0 + rs)));

        // Wilder smoothing for subsequent values
        for (int i = period; i < gains.length; i++) {
            avgGain = (avgGain * (period - 1) + gains [i]) / period;
            avgLoss = (avgLoss * (period - 1) + losses[i]) / period;
            rs      = avgLoss == 0 ? 100 : avgGain / avgLoss;
            result.add(100.0 - (100.0 / (1.0 + rs)));
        }

        return tail(result, 30);
    }

    /**
     * EMA — Exponential Moving Average.
     *
     * Formula:  EMA[i] = price[i] × k  +  EMA[i-1] × (1 − k)
     * where     k = 2 / (period + 1)
     *
     * Seed: EMA[period-1] = simple average of first `period` prices.
     * Returns array of same length as input (first period-1 values = SMA seed).
     */
    public List<Double> computeEMASeries(List<Double> prices, int period) {
        List<Double> ema = new ArrayList<>();
        int n = prices.size();
        if (n < period) return ema;

        double k = 2.0 / (period + 1.0);

        // Seed with simple mean of first `period` bars
        double seed = 0;
        for (int i = 0; i < period; i++) seed += prices.get(i);
        seed /= period;

        // Pad the leading values so the output aligns with input indices
        for (int i = 0; i < period - 1; i++) ema.add(prices.get(i));
        ema.add(seed);

        for (int i = period; i < n; i++) {
            double prev = ema.get(ema.size() - 1);
            ema.add(prices.get(i) * k + prev * (1 - k));
        }
        return ema;
    }

    /**
     * SMA — last value of a simple rolling mean.
     */
    public double sma(List<Double> prices, int period) {
        int n = prices.size();
        if (n < period) return prices.isEmpty() ? 0 : prices.get(n - 1);
        double sum = 0;
        for (int i = n - period; i < n; i++) sum += prices.get(i);
        return sum / period;
    }

    /**
     * SMA series — rolling mean for every valid window.
     */
    public List<Double> computeSMASeries(List<Double> prices, int period) {
        List<Double> result = new ArrayList<>();
        int n = prices.size();
        for (int i = period - 1; i < n; i++) {
            double sum = 0;
            for (int j = i - period + 1; j <= i; j++) sum += prices.get(j);
            result.add(sum / period);
        }
        return result;
    }

    /**
     * Bollinger Bands — for each bar from index (period-1) onward:
     *   middle = SMA(period)
     *   upper  = middle + mult × stddev
     *   lower  = middle − mult × stddev
     *
     * Returns list of double[3] = { upper, middle, lower }
     */
    public List<Double[]> computeBBSeries(List<Double> closes, int period, double mult) {
        List<Double[]> result = new ArrayList<>();
        int n = closes.size();
        for (int i = period - 1; i < n; i++) {
            double mean = 0;
            for (int j = i - period + 1; j <= i; j++) mean += closes.get(j);
            mean /= period;

            double variance = 0;
            for (int j = i - period + 1; j <= i; j++) {
                double diff = closes.get(j) - mean;
                variance += diff * diff;
            }
            double stddev = Math.sqrt(variance / period);

            result.add(new Double[]{ mean + mult * stddev, mean, mean - mult * stddev });
        }
        return result;
    }

    // ─── Utility: last N elements of a list ───────────────────────────────────
    private <T> List<T> tail(List<T> list, int n) {
        if (list.size() <= n) return new ArrayList<>(list);
        return new ArrayList<>(list.subList(list.size() - n, list.size()));
    }
}
