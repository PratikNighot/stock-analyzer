package com.stockanalyzer.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockanalyzer.model.CandleData;
import com.stockanalyzer.model.StockData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Fetches live stock quote and 90-day OHLCV history from Yahoo Finance.
 *
 * Yahoo Finance API (free, no key required):
 *   https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?interval=1d&range=3mo
 *
 * NSE symbols: append ".NS"  (e.g. RELIANCE.NS)
 * BSE symbols: append ".BO"  (e.g. RELIANCE.BO)
 */
@Service
public class StockDataService {

    private static final Logger log = LoggerFactory.getLogger(StockDataService.class);

    private static final String YAHOO_API =
        "https://query1.finance.yahoo.com/v8/finance/chart/%s?interval=1d&range=3mo&includePrePost=false";

    // Fallback to BSE if NSE symbol fails
    private static final String YAHOO_BSE_SUFFIX = ".BO";
    private static final String YAHOO_NSE_SUFFIX = ".NS";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    // Common sector mapping for major Indian companies
    private static final Map<String, String> SECTOR_MAP = new HashMap<>() {{
        put("RELIANCE",    "Energy & Conglomerates");
        put("TCS",         "Information Technology");
        put("INFY",        "Information Technology");
        put("WIPRO",       "Information Technology");
        put("HCLTECH",     "Information Technology");
        put("TECHM",       "Information Technology");
        put("HDFCBANK",    "Banking & Finance");
        put("ICICIBANK",   "Banking & Finance");
        put("SBIN",        "Banking & Finance");
        put("AXISBANK",    "Banking & Finance");
        put("KOTAKBANK",   "Banking & Finance");
        put("BAJFINANCE",  "NBFC & Finance");
        put("BAJAJFINSV",  "NBFC & Finance");
        put("TATAMOTORS",  "Automobile");
        put("MARUTI",      "Automobile");
        put("BAJAJ-AUTO",  "Automobile");
        put("EICHERMOT",   "Automobile");
        put("SUNPHARMA",   "Pharmaceuticals");
        put("DRREDDY",     "Pharmaceuticals");
        put("CIPLA",       "Pharmaceuticals");
        put("DIVISLAB",    "Pharmaceuticals");
        put("HINDUNILVR",  "FMCG");
        put("ITC",         "FMCG");
        put("NESTLEIND",   "FMCG");
        put("TITAN",       "Consumer Discretionary");
        put("ASIANPAINT",  "Paints & Chemicals");
        put("ULTRACEMCO",  "Cement");
        put("TATACONSUM",  "FMCG");
        put("POWERGRID",   "Utilities");
        put("NTPC",        "Utilities");
        put("ONGC",        "Oil & Gas");
        put("COALINDIA",   "Mining");
        put("JSWSTEEL",    "Steel & Metals");
        put("TATASTEEL",   "Steel & Metals");
        put("HINDALCO",    "Metals");
        put("ADANIPORTS",  "Infrastructure");
        put("LT",          "Infrastructure & Engineering");
        put("M&M",         "Automobile & Farm Equipment");
    }};

    @Autowired
    public StockDataService(RestTemplate restTemplate) {
        this.restTemplate    = restTemplate;
        this.objectMapper    = new ObjectMapper();
    }

    /**
     * Main entry point — tries NSE first, falls back to BSE.
     *
     * @param rawSymbol  user input like "RELIANCE" or "RELIANCE.NS"
     * @return populated StockData with candles[]
     * @throws RuntimeException if symbol not found on either exchange
     */
    public StockData fetchStockData(String rawSymbol) {
        String upper = rawSymbol.toUpperCase().trim();

        // If user already supplied exchange suffix, use it directly
        if (upper.endsWith(".NS") || upper.endsWith(".BO")) {
            return fetchFromYahoo(upper);
        }

        // Otherwise try NSE first, then BSE
        try {
            return fetchFromYahoo(upper + YAHOO_NSE_SUFFIX);
        } catch (Exception e) {
            log.warn("NSE lookup failed for {}, trying BSE: {}", upper, e.getMessage());
            return fetchFromYahoo(upper + YAHOO_BSE_SUFFIX);
        }
    }

    // ─── Private: HTTP call + JSON parse ──────────────────────────────────────

    private StockData fetchFromYahoo(String yahooSymbol) {
        String url = String.format(YAHOO_API, yahooSymbol);
        log.info("Fetching: {}", url);

        String json;
        try {
            json = restTemplate.getForObject(url, String.class);
        } catch (Exception e) {
            throw new RuntimeException("HTTP error fetching " + yahooSymbol + ": " + e.getMessage());
        }

        if (json == null || json.isBlank()) {
            throw new RuntimeException("Empty response for " + yahooSymbol);
        }

        return parseYahooResponse(json, yahooSymbol);
    }

    private StockData parseYahooResponse(String json, String yahooSymbol) {
        try {
            JsonNode root    = objectMapper.readTree(json);
            JsonNode result  = root.path("chart").path("result");

            if (result.isMissingNode() || result.isEmpty() || result.get(0).isNull()) {
                JsonNode err = root.path("chart").path("error");
                String   msg = err.isMissingNode() ? "No data" : err.path("description").asText("No data");
                throw new RuntimeException("Yahoo Finance: " + msg + " for " + yahooSymbol);
            }

            JsonNode data = result.get(0);
            JsonNode meta = data.path("meta");

            // ── Meta / live quote ──────────────────────────────────────────────
            String  symbol      = meta.path("symbol").asText(yahooSymbol);
            String  currency    = meta.path("currency").asText("INR");
            String  exchange    = meta.path("fullExchangeName").asText("NSE");
            double  price       = meta.path("regularMarketPrice").asDouble(0);
            double  prevClose   = meta.path("chartPreviousClose").asDouble(price);
            double  week52H     = meta.path("fiftyTwoWeekHigh").asDouble(0);
            double  week52L     = meta.path("fiftyTwoWeekLow").asDouble(0);
            long    volume      = meta.path("regularMarketVolume").asLong(0);
            String  shortName   = meta.path("shortName").asText(symbol);

            // Strip ".NS" / ".BO" for display
            String cleanSymbol = symbol.replace(".NS", "").replace(".BO", "");

            // ── Historical OHLCV ───────────────────────────────────────────────
            JsonNode timestamps = data.path("timestamp");
            JsonNode quote      = data.path("indicators").path("quote").get(0);

            if (quote == null || timestamps.isEmpty()) {
                throw new RuntimeException("No historical OHLCV data for " + yahooSymbol);
            }

            JsonNode opensNode  = quote.path("open");
            JsonNode highsNode  = quote.path("high");
            JsonNode lowsNode   = quote.path("low");
            JsonNode closesNode = quote.path("close");
            JsonNode volumeNode = quote.path("volume");

            SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM");
            sdf.setTimeZone(TimeZone.getTimeZone("Asia/Kolkata"));

            List<CandleData> candles   = new ArrayList<>();
            long             avgVolSum = 0;
            int              validBars = 0;

            for (int i = 0; i < timestamps.size(); i++) {
                // Skip bars where Yahoo returns null OHLCV (holidays / partial data)
                if (closesNode.get(i).isNull() || opensNode.get(i).isNull()) continue;

                double o = opensNode.get(i).asDouble();
                double h = highsNode.get(i).asDouble();
                double l = lowsNode.get(i).asDouble();
                double c = closesNode.get(i).asDouble();
                long   v = volumeNode.get(i).isNull() ? 0L : volumeNode.get(i).asLong();
                long   ts = timestamps.get(i).asLong();

                Date   date     = new Date(ts * 1000L);
                String dateStr  = sdf.format(date);

                candles.add(CandleData.builder()
                    .date(dateStr)
                    .timestamp(ts)
                    .open(o).high(h).low(l).close(c)
                    .volume(v)
                    .build());

                avgVolSum += v;
                validBars++;
            }

            if (candles.isEmpty()) {
                throw new RuntimeException("No valid candles parsed for " + yahooSymbol);
            }

            long   avgVolume   = validBars > 0 ? avgVolSum / validBars : volume;
            double change      = price - prevClose;
            double changePct   = prevClose != 0 ? (change / prevClose) * 100 : 0;

            // Use the last candle's OHLCV for today's open/high/low
            CandleData last = candles.get(candles.size() - 1);

            String baseSymbol = cleanSymbol;
            String sector     = SECTOR_MAP.getOrDefault(baseSymbol, "Equity");
            boolean isNse     = yahooSymbol.endsWith(".NS");

            return StockData.builder()
                .symbol(cleanSymbol)
                .yahooSymbol(yahooSymbol)
                .companyName(shortName)
                .exchange(isNse ? "NSE" : "BSE")
                .sector(sector)
                .currency(currency)
                .currentPrice(price)
                .previousClose(prevClose)
                .change(change)
                .changePct(changePct)
                .open(last.getOpen())
                .dayHigh(last.getHigh())
                .dayLow(last.getLow())
                .volume(volume > 0 ? volume : last.getVolume())
                .avgVolume(avgVolume)
                .week52High(week52H)
                .week52Low(week52L)
                .peRatio(0)     // Yahoo v8 doesn't include PE in chart endpoint; can add a separate quote call
                .marketCapCr(0)
                .candles(candles)
                .build();

        } catch (RuntimeException re) {
            throw re;
        } catch (Exception e) {
            throw new RuntimeException("Parse error for " + yahooSymbol + ": " + e.getMessage(), e);
        }
    }
}
