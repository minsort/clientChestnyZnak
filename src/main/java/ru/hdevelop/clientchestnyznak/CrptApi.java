package ru.hdevelop.clientchestnyznak;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

@Slf4j
public class CrptApi {
    @Getter
    private final RateLimiter rateLimiter;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public CrptApi(TimeUnit timeUnitString, int requestLimit) {
        checkRequestLimit(requestLimit);

        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(requestLimit)
                .limitRefreshPeriod(TimeUnitConverter.toDuration(timeUnitString))
                .timeoutDuration(Duration.ofMinutes(1)) // ожидаем разрешение до 1 минуты
                .build();

        this.rateLimiter = RateLimiter.of("crpt-api", config);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        this.objectMapper = new ObjectMapper();
        objectMapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    private void checkRequestLimit(int requestLimit) {
        if (requestLimit <= 0) {
            throw new IllegalArgumentException("Параметр api.request-limit должен быть > 0");
        }
    }

    @Slf4j
    public static class IntroGoodsProducedRF {

        private final CrptApi crptApi;
        private final static String URL_CREATE_DOC = "https://ismp.crpt.ru/api/v3/lk/documents/create";

        public IntroGoodsProducedRF(TimeUnit timeUnit, int requestLimit) {
            this.crptApi = new CrptApi(timeUnit, requestLimit);
        }

        public CreateDocResponse createDocPutCirculationRF(Object document, String signature, String productGroup, String bearerToken) {
            // ограничитель запросов
            RateLimiter.waitForPermission(crptApi.getRateLimiter());

            if (document == null) throw new RuntimeException("Документ не может быть null!");
            String documentJson = objToJson(document);
            String productDocumentBase64 = Base64.getEncoder().encodeToString(documentJson.getBytes(StandardCharsets.UTF_8));
            // 3) Формируем тело запроса (DTO Request)
            CreateDocRequest req = createDocRequest(productDocumentBase64, productGroup, signature);

            String requestBody = createRequestBody(req);

            String uri = URL_CREATE_DOC;
            if (productGroup != null && !productGroup.isBlank()) {
                uri = uri + "?pg=" + URLEncoder.encode(productGroup, StandardCharsets.UTF_8);
            }

            HttpRequest httpRequest = createHttpRequest(uri, bearerToken, requestBody);

            HttpResponse<String> response;
            try {
                response = crptApi.httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            } catch (IOException | InterruptedException e) {
                throw new CrptApiException("Ошибка выполнения HTTP запроса", -1, e);
            }
            int status = response.statusCode();
            String body = response.body();

            CreateDocResponse createDocResponse = createDocResponse(status, body);
            if (status >= 200 && status < 300) {
                return createDocResponse;
            } else {
                String errorMessage = createDocResponse.getError_message() != null ? createDocResponse.getError_message() : body;
                throw new CrptApiException("Ошибка запроса: HTTP " + status + " - " + errorMessage, status, createDocResponse);
            }
        }

        CreateDocResponse createDocResponse(int status, String body) {
            try {
                return crptApi.objectMapper.readValue(body, CreateDocResponse.class);
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
        }

        private String createRequestBody(CreateDocRequest req) {
            try {
                return crptApi.objectMapper.writeValueAsString(req);
            } catch (JsonProcessingException e) {
                log.error("Ошибка сериализации CreateDocRequest в JSON", e);
                throw new IllegalStateException("Не удалось преобразовать CreateDocRequest в JSON", e);
            }
        }

        private HttpRequest createHttpRequest(String uri, String bearerToken, String requestBody) {
            return HttpRequest.newBuilder()
                    .uri(URI.create(uri))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer " + bearerToken)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();
        }

        private CreateDocRequest createDocRequest(String productDocumentBase64, String productGroup, String signature) {
            return CreateDocRequest.builder()
                    .document_format(DocumentFormat.MANUAL.name())
                    .product_document(productDocumentBase64)
                    .product_group(productGroup)
                    .signature(signature)
                    .type(DocumentType.LP_INTRODUCE_GOODS.name())
                    .build();
        }

        private String objToJson(Object document) {
            try {
                return crptApi.objectMapper.writeValueAsString(document);
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Не удалось сериализовать объект в JSON", e);
            }
        }
    }

    @Data
    @Builder
    public static class CreateDocRequest {
        private String document_format;
        private String product_document;
        private String product_group;
        private String signature;
        private String type;
    }

    @Data
    @Builder
    public static class CreateDocResponse {
        private String value;
        private String code;
        private String error_message;
        private String description;
    }

    public enum DocumentType {
        LP_INTRODUCE_GOODS,
        LP_SHIP_GOODS,
        LK_REMARK;
    }

    public enum DocumentFormat {
        MANUAL,
        XML,
        CSV
    }

    @Getter
    public static class CrptApiException extends RuntimeException {
        private final int httpStatus;
        private final CreateDocResponse parsedError;

        public CrptApiException(String message, int httpStatus, CreateDocResponse parsedError) {
            super(message);
            this.httpStatus = httpStatus;
            this.parsedError = parsedError;
        }

        public CrptApiException(String message, int httpStatus, Throwable cause) {
            super(message, cause);
            this.httpStatus = httpStatus;
            this.parsedError = null;
        }
    }

    public static class TimeUnitConverter {
        protected static Duration toDuration(TimeUnit timeUnit) {
            return switch (timeUnit) {
                case NANOSECONDS -> Duration.ofNanos(1);
                case MICROSECONDS -> Duration.ofNanos(1_000);
                case MILLISECONDS -> Duration.ofMillis(1);
                case SECONDS -> Duration.ofSeconds(1);
                case MINUTES -> Duration.ofMinutes(1);
                case HOURS -> Duration.ofHours(1);
                case DAYS -> Duration.ofDays(1);
                default -> throw new IllegalArgumentException("Неподдерживаемый временной модуль: " + timeUnit);
            };
        }
    }

}
