package ru.hdevelop.clientchestnyznak;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import lombok.Getter;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

public class CrptApi {
    @Getter
    private final RateLimiter rateLimiter;

    public CrptApi(TimeUnit timeUnitString, int requestLimit) {
        checkRequestLimit(requestLimit);

        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(requestLimit)
                .limitRefreshPeriod(new TimeUnitConverter().toDuration(timeUnitString))
                .timeoutDuration(Duration.ofMinutes(1)) //todo Ждем 1 минуту, пока не появится разрешение (ИМХО)
                .build();

        this.rateLimiter = RateLimiter.of("crpt-api", config);
    }

    private void checkRequestLimit(int requestLimit) {
        if (requestLimit <= 0) {
            throw new IllegalArgumentException("Параметр api.request-limit должен быть > 0");
        }
    }

    public static class IntroGoodsProducedRF {

        private final CrptApi crptApi;
        private final static String URL_CREATE_DOC = "https://ismp.crpt.ru/api/v3/lk/documents/create";

        public IntroGoodsProducedRF(TimeUnit timeUnit, int requestLimit) {
            this.crptApi = new CrptApi(timeUnit, requestLimit);
        }

        public void createDocPutCirculationRF(Object document, String signature) {
            RateLimiter.waitForPermission(crptApi.getRateLimiter());
            System.out.println("Calling API " + document + " with signature " + signature);
        }
    }

    public static class TimeUnitConverter {
        private Duration toDuration(TimeUnit timeUnit) {
            switch (timeUnit) {
                case NANOSECONDS:
                    return Duration.ofNanos(1);
                case MICROSECONDS:
                    return Duration.ofNanos(1000);
                case MILLISECONDS:
                    return Duration.ofMillis(1);
                case SECONDS:
                    return Duration.ofSeconds(1);
                case MINUTES:
                    return Duration.ofMinutes(1);
                case HOURS:
                    return Duration.ofHours(1);
                case DAYS:
                    return Duration.ofDays(1);
                default:
                    throw new IllegalArgumentException("Неподдерживаемый временной модуль: " + timeUnit);
            }
        }
    }
}
