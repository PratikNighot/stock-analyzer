# NSE / BSE Swing Trade Analyzer — Spring Boot

A full-stack technical analysis dashboard for Indian stock markets.
Live OHLCV data from Yahoo Finance · RSI · MACD · Bollinger Bands ·
Candlestick pattern detection · Weighted swing signal score (0–100).

---

## Quick Start (local machine)

### Prerequisites
- Java 17+  →  https://adoptium.net
- Maven 3.8+  →  https://maven.apache.org/download.cgi

### Run
```bash
cd stock-analyzer
mvn spring-boot:run
```
Open http://localhost:8080 in your browser.
No API key required — data comes from Yahoo Finance (free).

### Build a runnable JAR
```bash
mvn clean package -DskipTests
java -jar target/stock-analyzer-1.0.0.jar
```

---

## Push to GitHub

```bash
# 1. Create a new repo on github.com  (name: stock-analyzer)

# 2. In this folder:
git init
git add .
git commit -m "Initial commit: NSE/BSE Swing Trade Analyzer"
git remote add origin https://github.com/YOUR_USERNAME/stock-analyzer.git
git push -u origin main
```

---

## API Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/analyze/{symbol}` | Full analysis JSON for any NSE/BSE symbol |
| GET | `/api/health` | Health check |

### Example
```
GET http://localhost:8080/api/analyze/RELIANCE
GET http://localhost:8080/api/analyze/TCS
GET http://localhost:8080/api/analyze/HDFCBANK.NS
```

---

## Project Structure

```
stock-analyzer/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/stockanalyzer/
    │   ├── StockAnalyzerApplication.java     ← Entry point
    │   ├── controller/
    │   │   └── StockController.java          ← REST: GET /api/analyze/{symbol}
    │   ├── service/
    │   │   ├── StockDataService.java         ← Yahoo Finance HTTP + JSON parse
    │   │   ├── IndicatorService.java         ← RSI, EMA, MACD, SMA, BB (pure Java)
    │   │   ├── PatternService.java           ← Candlestick pattern detection
    │   │   └── SignalScoreService.java       ← Score + narrative + response assembly
    │   └── model/
    │       ├── CandleData.java               ← OHLCV per session
    │       ├── StockData.java                ← Live quote + candle list
    │       ├── IndicatorResult.java          ← All indicator values
    │       ├── PatternResult.java            ← Detected pattern
    │       └── AnalysisResponse.java         ← Full JSON response to frontend
    └── resources/
        ├── application.properties
        └── static/
            └── index.html                    ← Dark-theme SPA frontend
```

---

## Algorithms Implemented

### RSI — Relative Strength Index (14-period, Wilder's smoothing)
```
Gains[i]  = max(0, close[i] - close[i-1])
Losses[i] = max(0, close[i-1] - close[i])

Seed:  avgGain = mean(Gains[0..13])
       avgLoss = mean(Losses[0..13])

Wilder: avgGain = (prevAvgGain × 13 + Gain[i]) / 14
        avgLoss = (prevAvgLoss × 13 + Loss[i]) / 14

RS  = avgGain / avgLoss
RSI = 100 − (100 / (1 + RS))
```

### EMA — Exponential Moving Average
```
k       = 2 / (period + 1)
EMA[i]  = price[i] × k  +  EMA[i-1] × (1 − k)
Seed    = SMA of first `period` prices
```

### MACD (12, 26, 9)
```
MACD Line   = EMA(12) − EMA(26)
Signal Line = EMA(9) of MACD Line
Histogram   = MACD Line − Signal Line
Crossover   = histogram changes sign between last 2 bars
```

### Bollinger Bands (20, ±2σ)
```
Middle = SMA(20)
StdDev = sqrt( mean( (close − middle)² ) )
Upper  = Middle + 2 × StdDev
Lower  = Middle − 2 × StdDev
BB%    = (price − Lower) / (Upper − Lower) × 100
```

### Signal Score Weights
| Factor | Max | Criteria |
|--------|-----|----------|
| RSI zone | 25 | Oversold (<30) = best |
| MACD | 25 | Bullish crossover = best |
| Price vs SMA-20/50 | 20 | Above both = best |
| 52W range entry | 15 | Bottom 25% = best |
| Volume vs avg | 15 | >1.5× avg = best |
| Pattern bonus | ±5 | +5 bullish, −5 bearish pattern |

---

## Data Source
Yahoo Finance public API — no API key required.
NSE symbols: append `.NS`  (e.g. RELIANCE.NS)
BSE symbols: append `.BO`  (e.g. RELIANCE.BO)

The app auto-tries NSE first, then BSE as fallback.

---

## Disclaimer
For educational purposes only. Not financial advice.
Always consult a SEBI-registered investment advisor.
