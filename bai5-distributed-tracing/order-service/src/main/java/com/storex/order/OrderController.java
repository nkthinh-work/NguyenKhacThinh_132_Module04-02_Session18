package com.storex.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import java.util.Map;

@RestController
public class OrderController {
    private static final Logger log = LoggerFactory.getLogger(OrderController.class);
    private final RestClient client;

    public OrderController(RestClient.Builder builder, @Value("${services.user-url}") String baseUrl) {
        // Builder do Spring Boot quản lý tự động truyền tracing headers.
        this.client = builder.baseUrl(baseUrl).build();
    }

    @GetMapping("/orders/{id}")
    public ResponseEntity<?> handle(@PathVariable String id, @RequestParam(defaultValue = "false") boolean fail) {
        log.info("order-service received request for {}", id);
        try {
            String result = client.get()
                    .uri("/users/{id}?fail={fail}", id, fail)
                    .retrieve().body(String.class);
            log.info("order-service completed request for {}", id);
            return ResponseEntity.ok().header("Content-Type", "application/json").body(result);
        } catch (RestClientException e) {
            log.error("order-service: user service call failed for {}", id);
            return ResponseEntity.status(502).body(Map.of("service", "order-service", "error", "Downstream failure", "id", id));
        }
    }
}
