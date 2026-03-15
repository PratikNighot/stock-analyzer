package com.stockanalyzer.service;

import com.stockanalyzer.model.AnalysisResponse;
import com.stockanalyzer.model.IndicatorResult;
import com.stockanalyzer.model.PatternResult;
import com.stockanalyzer.model.StockData;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Computes a 0–100 swing trade signal score using 5 weighted factors.
 *
 * Score breakdown:
 * ┌─────────────────────┬──────────┬───────────────────────────────────────────┐
 * │ Factor              │ Max pts  │ Logic                                     │
 * ├─────────────────────┼──────────┼───────────────────────────────────────────┤
 * │ RSI zone            │   25     │ Oversold = best; Overbought = worst        │
 * │ MACD                │   25     │ Bullish cross = max; bearish = min         │
 * │ Price vs MA trend   │   20     │ Above SMA-20 & SMA-50 = best              │
 * │ 52-week range entry │   15     │ Lower 30% of range = best risk/reward      │
 * │ Volume confirmation │   15     │ Volume > avg = confirms move              │
 * └─────────────────────┴──────────┴───────────────────────────────────────────┘
 */
@Service
public class SignalScoreService {

    public AnalysisResponse buildResponse(StockData stock,
                                          IndicatorResult ind,
                                          List<PatternResult> patterns) {

        double cp  = stock.getCurrentPrice();
        double rsi = ind.getRsiCurrent();

        // ── Factor 1: RSI (25 pts) ─────────────────────────────────────────────
        int scoreRsi;
        if      (rsi < 30)  scoreRsi = 25;   // Oversold — prime swing entry
        else if (rsi < 45)  scoreRsi = 20;
        else if (rsi < 60)  scoreRsi = 15;
        else if (rsi < 70)  scoreRsi = 8;
        else                scoreRsi = 3;    // Overbought — late entry risk

        // ── Factor 2: MACD (25 pts) ────────────────────────────────────────────
        int scoreMacd;
        if      (ind.isMacdBullish() && ind.isMacdCrossover()) scoreMacd = 25;
        else if (ind.isMacdBullish())                           scoreMacd = 18;
        else if (ind.isMacdCrossover())                         scoreMacd = 12;
        else                                                    scoreMacd = 4;

        // ── Factor 3: Trend — price vs moving averages (20 pts) ───────────────
        int scoreTrend;
        if      (cp > ind.getSma20() && cp > ind.getSma50()) scoreTrend = 20;
        else if (cp > ind.getSma20())                         scoreTrend = 13;
        else if (cp > ind.getSma50())                         scoreTrend = 8;
        else                                                  scoreTrend = 3;

        // ── Factor 4: 52-week range position (15 pts) ─────────────────────────
        int scoreRange;
        double rp = ind.getRangePosition();
        if      (rp < 25)  scoreRange = 15;  // Bottom quartile = high reward potential
        else if (rp < 45)  scoreRange = 12;
        else if (rp < 65)  scoreRange = 8;
        else               scoreRange = 4;   // Near 52W high = limited upside

        // ── Factor 5: Volume confirmation (15 pts) ────────────────────────────
        int scoreVolume;
        double vr = ind.getVolumeRatio();
        if      (vr > 1.5)  scoreVolume = 15;
        else if (vr > 1.2)  scoreVolume = 11;
        else if (vr > 0.8)  scoreVolume = 6;
        else                scoreVolume = 2;  // Low volume = weak conviction

        int total = Math.min(100, scoreRsi + scoreMacd + scoreTrend + scoreRange + scoreVolume);

        // ── Pattern bonus (+5 if a bullish pattern detected) ──────────────────
        boolean hasBullishPattern = patterns.stream()
            .anyMatch(p -> p.getBias() == PatternResult.Bias.BULLISH);
        boolean hasBearishPattern = patterns.stream()
            .anyMatch(p -> p.getBias() == PatternResult.Bias.BEARISH);
        if (hasBullishPattern) total = Math.min(100, total + 5);
        if (hasBearishPattern) total = Math.max(0,   total - 5);

        // ── Label + colour ─────────────────────────────────────────────────────
        String label, colour;
        if      (total >= 72) { label = "STRONG BUY";  colour = "#1D9E75"; }
        else if (total >= 57) { label = "BUY";          colour = "#5DCAA5"; }
        else if (total >= 43) { label = "HOLD";         colour = "#BA7517"; }
        else if (total >= 28) { label = "SELL";         colour = "#D85A30"; }
        else                  { label = "STRONG SELL";  colour = "#993C1D"; }

        // ── Support / Resistance: use Bollinger Band + 52W levels ─────────────
        double support    = Math.max(ind.getBbLower(), stock.getWeek52Low());
        double resistance = Math.min(ind.getBbUpper(), stock.getWeek52High());

        // ── Narrative ──────────────────────────────────────────────────────────
        String text = buildNarrative(stock, ind, total, label);

        // ── Chart labels: last 30 candle dates ────────────────────────────────
        List<String> labels = stock.getCandles().stream()
            .skip(Math.max(0, stock.getCandles().size() - 30))
            .map(CandleData -> CandleData.getDate())
            .toList();

        return AnalysisResponse.builder()
            .symbol(stock.getSymbol())
            .companyName(stock.getCompanyName())
            .exchange(stock.getExchange())
            .sector(stock.getSector())
            .currentPrice(cp)
            .change(stock.getChange())
            .changePct(stock.getChangePct())
            .open(stock.getOpen())
            .dayHigh(stock.getDayHigh())
            .dayLow(stock.getDayLow())
            .volume(stock.getVolume())
            .avgVolume(stock.getAvgVolume())
            .week52High(stock.getWeek52High())
            .week52Low(stock.getWeek52Low())
            .peRatio(stock.getPeRatio())
            .marketCapCr(stock.getMarketCapCr())
            .indicators(ind)
            .patterns(patterns)
            .signalScore(total)
            .signalLabel(label)
            .signalColor(colour)
            .scoreRsi(scoreRsi)
            .scoreMacd(scoreMacd)
            .scoreTrend(scoreTrend)
            .scoreRange(scoreRange)
            .scoreVolume(scoreVolume)
            .supportLevel(support)
            .resistanceLevel(resistance)
            .analysisText(text)
            .candles(stock.getCandles().stream()
                .skip(Math.max(0, stock.getCandles().size() - 30))
                .toList())
            .chartLabels(labels)
            .build();
    }

    // ─── Narrative builder ────────────────────────────────────────────────────

    private String buildNarrative(StockData s, IndicatorResult ind, int score, String label) {
        double cp  = s.getCurrentPrice();
        double rsi = ind.getRsiCurrent();
        double rp  = ind.getRangePosition();

        StringBuilder sb = new StringBuilder();

        sb.append(s.getSymbol())
          .append(" is trading at ₹").append(String.format("%.2f", cp)).append(". ");

        // Trend context
        if (cp > ind.getSma20() && cp > ind.getSma50()) {
            sb.append("Price is above both the 20-day SMA (₹")
              .append(String.format("%.2f", ind.getSma20()))
              .append(") and 50-day SMA — confirming an uptrend. ");
        } else if (cp > ind.getSma20()) {
            sb.append("Price is above the 20-day SMA but below the 50-day SMA — short-term bullish, "
                    + "medium-term still developing. ");
        } else {
            sb.append("Price is below the 20-day SMA (₹")
              .append(String.format("%.2f", ind.getSma20()))
              .append(") — near-term weakness. Watch for a reclaim of this level. ");
        }

        // RSI commentary
        if (rsi < 30) {
            sb.append("RSI at ").append(String.format("%.1f", rsi))
              .append(" is in oversold territory — historically a high-probability swing entry zone. ");
        } else if (rsi > 70) {
            sb.append("RSI at ").append(String.format("%.1f", rsi))
              .append(" is overbought — consider waiting for a pullback before entering a new swing. ");
        } else {
            sb.append("RSI at ").append(String.format("%.1f", rsi)).append(" is in neutral territory")
              .append(rsi > 50 ? ", with a slight bullish lean. " : ". ");
        }

        // MACD
        if (ind.isMacdBullish() && ind.isMacdCrossover()) {
            sb.append("A fresh MACD bullish crossover adds conviction to the setup. ");
        } else if (ind.isMacdBullish()) {
            sb.append("MACD line is above signal, supporting the bullish bias. ");
        } else {
            sb.append("MACD remains below signal — wait for a crossover to confirm momentum shift. ");
        }

        // 52W position
        sb.append("Stock is at ").append(String.format("%.0f", rp))
          .append("% of its 52-week range. ");

        // Score-based action
        if      (score >= 72) sb.append("Overall setup scores ").append(score)
                                 .append("/100 (").append(label).append(") — multiple indicators aligned. "
                                 + "Consider building a position with a stop-loss below support.");
        else if (score >= 57) sb.append("Score of ").append(score)
                                 .append("/100 (").append(label).append(") — moderately favourable. "
                                 + "A phased entry near support with a defined stop is sensible.");
        else if (score >= 43) sb.append("Mixed signals at ").append(score)
                                 .append("/100 (").append(label).append("). "
                                 + "Wait for a clearer trigger — either an RSI reset or a MACD crossover.");
        else                  sb.append("Score of ").append(score)
                                 .append("/100 (").append(label).append(") — unfavourable conditions. "
                                 + "Better swing setups may be available elsewhere.");

        return sb.toString();
    }
}
