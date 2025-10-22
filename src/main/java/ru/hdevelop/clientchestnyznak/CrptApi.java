package ru.hdevelop.clientchestnyznak;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class CrptApi {
    private final RateLimiter rateLimiter;
    private final String url;

    public CrptApi(
            @Value("${api.url}") String url,
            @Value("${api.time-unit}") String timeUnitString,
            @Value("${api.request-limit}") int requestLimit
    ) {
        checkRequestLimit(requestLimit);
        this.url = url;
        TimeUnit timeUnit = TimeUnit.valueOf(timeUnitString.toUpperCase());

        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(requestLimit)
                .limitRefreshPeriod(toDuration(timeUnit))
                .timeoutDuration(Duration.ofMinutes(1)) //todo Ждем 1 минуту, пока не появится разрешение (ИМХО)
                .build();

        this.rateLimiter = RateLimiter.of("crpt-api", config);
    }

    private void checkRequestLimit(int requestLimit) {
        if (requestLimit <= 0) {
            throw new IllegalArgumentException("Параметр api.request-limit должен быть > 0");
        }
    }

    private Duration toDuration(TimeUnit timeUnit) {
        switch (timeUnit) {
            case NANOSECONDS: return Duration.ofNanos(1);
            case MICROSECONDS: return Duration.ofNanos(1000);
            case MILLISECONDS: return Duration.ofMillis(1);
            case SECONDS: return Duration.ofSeconds(1);
            case MINUTES: return Duration.ofMinutes(1);
            case HOURS: return Duration.ofHours(1);
            case DAYS: return Duration.ofDays(1);
            default: throw new IllegalArgumentException("Неподдерживаемый временной модуль: " + timeUnit);
        }
    }

    public void CreateDocPutCirculation(Object document, String signature) {
        RateLimiter.waitForPermission(rateLimiter);
        IntroGoodsProducedRussian.createDocPutCirculationRF(document, signature);

    }

    @Component
    private static class IntroGoodsProducedRussian{
        @Value("${api.url}")
        private static String url;

        private static void createDocPutCirculationRF(Object document, String signature){
            System.out.println("Calling API: " + url);
        }
    }
}