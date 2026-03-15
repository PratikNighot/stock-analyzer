package com.stockanalyzer.controller;

import com.stockanalyzer.model.AnalysisResponse;
import com.stockanalyzer.model.IndicatorResult;
import com.stockanalyzer.model.PatternResult;
import com.stockanalyzer.model.StockData;
import com.stockanalyzer.service.IndicatorService;
import com.stockanalyzer.service.PatternService;
import com.stockanalyzer.service.SignalScoreService;
import com.stockanalyzer.service.StockDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for the Stock Analyzer API.
 *
 * Endpoints:
 *   GET /api/analyze/{symbol}   → full AnalysisResponse JSON
 *   GET /api/health             → sanity check
 */
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")   // Allow the frontend JS to call this API
public class StockController {

    private static final Logger log = LoggerFactory.getLogger(StockController.class);

    private final StockDataService   stockDataService;
    private final IndicatorService   indicatorService;
    private final PatternService     patternService;
    private final SignalScoreService signalScoreService;

    @Autowired
    public StockController(StockDataService   stockDataService,
                           IndicatorService   indicatorService,
                           PatternService     patternService,
                           SignalScoreService signalScoreService) {
        this.stockDataService   = stockDataService;
        this.indicatorService   = indicatorService;
        this.patternService     = patternService;
        this.signalScoreService = signalScoreService;
    }

    /**
     * Main analysis endpoint.
     *
     * Flow:
     *   1. Fetch live OHLCV data from Yahoo Finance
     *   2. Compute RSI, MACD, SMA, Bollinger Bands
     *   3. Detect candlestick patterns in last 3 sessions
     *   4. Compute signal score (0–100) and build narrative
     *   5. Return full JSON to frontend
     *
     * Example: GET /api/analyze/RELIANCE
     *          GET /api/analyze/TCS
     *          GET /api/analyze/HDFCBANK
     */
    @GetMapping("/analyze/{symbol}")
    public ResponseEntity<?> analyzeStock(@PathVariable String symbol) {

        if (symbol == null || symbol.isBlank()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Symbol cannot be empty"));
        }

        String clean = symbol.trim().toUpperCase();
        log.info("Analysis requested for: {}", clean);

        try {
            // Step 1 — live data
            StockData stock = stockDataService.fetchStockData(clean);
            log.info("Fetched {} candles for {}", stock.getCandles().size(), clean);

            // Step 2 — technical indicators
            IndicatorResult indicators = indicatorService.compute(stock);

            // Step 3 — candlestick patterns
            List<PatternResult> patterns = patternService.detect(stock.getCandles());

            // Step 4 & 5 — score + response assembly
            AnalysisResponse response = signalScoreService.buildResponse(stock, indicators, patterns);

            log.info("Analysis complete for {} — score: {}/100 ({})",
                clean, response.getSignalScore(), response.getSignalLabel());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error analysing {}: {}", clean, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of(
                    "error",  "Could not analyse symbol: " + clean,
                    "detail", e.getMessage()
                ));
        }
    }

    /**
     * Health check — useful for confirming the server is up before hosting.
     * GET /api/health → { "status": "UP", "service": "NSE-BSE Stock Analyzer" }
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status",  "UP",
            "service", "NSE-BSE Stock Analyzer",
            "version", "1.0.0"
        ));
    }
}
