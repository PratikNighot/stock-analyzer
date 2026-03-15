package com.stockanalyzer.service;

import com.stockanalyzer.model.CandleData;
import com.stockanalyzer.model.PatternResult;
import com.stockanalyzer.model.PatternResult.Bias;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects common candlestick reversal patterns using the last 3 trading sessions.
 *
 * Patterns implemented (all standard TA definitions):
 *  1-candle : Doji, Hammer, Shooting Star
 *  2-candle : Bullish Engulfing, Bearish Engulfing
 *  3-candle : Morning Star, Evening Star
 *
 * Each rule is deliberately generous to accommodate real-world (imperfect) candles.
 */
@Service
public class PatternService {

    /**
     * Scan the last 3 candles and return all matching patterns.
     *
     * @param candles full candle list (oldest first); must have >= 3 entries
     */
    public List<PatternResult> detect(List<CandleData> candles) {
        List<PatternResult> patterns = new ArrayList<>();
        int n = candles.size();
        if (n < 3) return patterns;

        CandleData c1 = candles.get(n - 3);   // 3 sessions ago
        CandleData c2 = candles.get(n - 2);   // yesterday / session-before-last
        CandleData c3 = candles.get(n - 1);   // most recent session

        // ── 1-candle patterns (based on c3 only) ──────────────────────────────
        detectDoji          (c3, patterns);
        detectHammer        (c3, patterns);
        detectShootingStar  (c3, patterns);

        // ── 2-candle patterns (c2 + c3) ───────────────────────────────────────
        detectBullishEngulfing(c2, c3, patterns);
        detectBearishEngulfing(c2, c3, patterns);

        // ── 3-candle patterns (c1 + c2 + c3) ─────────────────────────────────
        detectMorningStar(c1, c2, c3, patterns);
        detectEveningStar(c1, c2, c3, patterns);

        return patterns;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  1-candle patterns
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * DOJI: open ≈ close (body/range ratio < 10%).
     * Signals: indecision between buyers and sellers.
     */
    private void detectDoji(CandleData c, List<PatternResult> out) {
        if (c.totalRange() == 0) return;
        if (c.bodyRatio() < 0.10) {
            out.add(PatternResult.builder()
                .name("Doji")
                .bias(Bias.NEUTRAL)
                .candlesUsed(1)
                .description("Market indecision — a neutral candle where open ≈ close. "
                            + "Watch the next session for breakout direction.")
                .build());
        }
    }

    /**
     * HAMMER (bullish reversal):
     *  - Small body at the TOP of the range
     *  - Long lower wick (≥ 2× body size)
     *  - Short or absent upper wick (≤ 0.5× body)
     *  - Appears after a downtrend
     */
    private void detectHammer(CandleData c, List<PatternResult> out) {
        double body  = c.bodySize();
        double range = c.totalRange();
        if (range == 0 || body == 0) return;
        if (c.lowerWick() >= body * 2.0 && c.upperWick() <= body * 0.5) {
            out.add(PatternResult.builder()
                .name("Hammer")
                .bias(Bias.BULLISH)
                .candlesUsed(1)
                .description("Bullish reversal signal — sellers pushed price lower but buyers "
                            + "reclaimed ground, leaving a long lower wick. Watch for confirmation.")
                .build());
        }
    }

    /**
     * SHOOTING STAR (bearish reversal):
     *  - Small body at the BOTTOM of the range
     *  - Long upper wick (≥ 2× body)
     *  - Short or absent lower wick (≤ 0.5× body)
     *  - Appears after an uptrend
     */
    private void detectShootingStar(CandleData c, List<PatternResult> out) {
        double body = c.bodySize();
        if (body == 0) return;
        if (c.upperWick() >= body * 2.0 && c.lowerWick() <= body * 0.5) {
            out.add(PatternResult.builder()
                .name("Shooting Star")
                .bias(Bias.BEARISH)
                .candlesUsed(1)
                .description("Bearish reversal signal — buyers pushed price higher but sellers "
                            + "rejected the move, creating a long upper wick near resistance.")
                .build());
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  2-candle patterns
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * BULLISH ENGULFING:
     *  - c2 is bearish (red)
     *  - c3 is bullish (green) AND its body completely wraps c2's body
     */
    private void detectBullishEngulfing(CandleData c2, CandleData c3, List<PatternResult> out) {
        if (!c2.isBullish() && c3.isBullish()
                && c3.getOpen()  < c2.getClose()
                && c3.getClose() > c2.getOpen()) {
            out.add(PatternResult.builder()
                .name("Bullish Engulfing")
                .bias(Bias.BULLISH)
                .candlesUsed(2)
                .description("Strong 2-candle bullish reversal — the green body completely "
                            + "engulfs the previous red body, signalling buyers took control.")
                .build());
        }
    }

    /**
     * BEARISH ENGULFING:
     *  - c2 is bullish (green)
     *  - c3 is bearish (red) AND its body completely wraps c2's body
     */
    private void detectBearishEngulfing(CandleData c2, CandleData c3, List<PatternResult> out) {
        if (c2.isBullish() && !c3.isBullish()
                && c3.getOpen()  > c2.getClose()
                && c3.getClose() < c2.getOpen()) {
            out.add(PatternResult.builder()
                .name("Bearish Engulfing")
                .bias(Bias.BEARISH)
                .candlesUsed(2)
                .description("Strong 2-candle bearish reversal — the red body completely "
                            + "engulfs the previous green body, signalling sellers took over.")
                .build());
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  3-candle patterns
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * MORNING STAR (bullish reversal):
     *  - c1: large bearish candle
     *  - c2: small body (Doji-like), gaps down from c1
     *  - c3: large bullish candle that closes past mid-point of c1
     */
    private void detectMorningStar(CandleData c1, CandleData c2, CandleData c3, List<PatternResult> out) {
        if (!c1.isBullish()
                && c2.bodyRatio() < 0.35          // small middle candle
                && c3.isBullish()
                && c3.getClose() > (c1.getOpen() + c1.getClose()) / 2.0) {
            out.add(PatternResult.builder()
                .name("Morning Star")
                .bias(Bias.BULLISH)
                .candlesUsed(3)
                .description("3-candle bullish reversal: bearish candle → small indecision candle "
                            + "→ strong bullish candle. Classic swing trade entry setup.")
                .build());
        }
    }

    /**
     * EVENING STAR (bearish reversal):
     *  - c1: large bullish candle
     *  - c2: small body, gaps up from c1
     *  - c3: large bearish candle that closes below mid-point of c1
     */
    private void detectEveningStar(CandleData c1, CandleData c2, CandleData c3, List<PatternResult> out) {
        if (c1.isBullish()
                && c2.bodyRatio() < 0.35
                && !c3.isBullish()
                && c3.getClose() < (c1.getOpen() + c1.getClose()) / 2.0) {
            out.add(PatternResult.builder()
                .name("Evening Star")
                .bias(Bias.BEARISH)
                .candlesUsed(3)
                .description("3-candle bearish reversal: bullish candle → small indecision candle "
                            + "→ strong bearish candle. Consider tightening stop-loss or taking profit.")
                .build());
        }
    }
}
