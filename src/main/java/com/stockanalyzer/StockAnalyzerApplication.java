package com.stockanalyzer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

/**
 * NSE/BSE Swing Trade Analyzer
 * Spring Boot entry point
 *
 * Run: mvn spring-boot:run
 * Open: http://localhost:8080
 */
@SpringBootApplication
public class StockAnalyzerApplication {

    public static void main(String[] args) {
        SpringApplication.run(StockAnalyzerApplication.class, args);
    }

    /**
     * RestTemplate bean for making HTTP calls to Yahoo Finance API
     * Yahoo Finance provides free OHLCV data for NSE (.NS) and BSE (.BO) symbols
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
