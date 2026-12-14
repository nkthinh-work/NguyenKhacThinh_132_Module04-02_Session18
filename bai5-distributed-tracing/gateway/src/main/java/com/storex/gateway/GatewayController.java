package com.storex.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import java.util.Map;

@RestController
public class GatewayController {
    private static final Logger log = LoggerFactory.getLogger(GatewayController.class);
    private final RestClient client;

    public GatewayController(RestClient.Builder builder, @Value("${services.order-url}") String baseUrl) {
        // Builder do Spring Boot quản lý tự động truyền tracing headers.
        this.client = builder.baseUrl(baseUrl).build();
    }

    @GetMapping("/api/orders/{id}")
    public ResponseEntity<?> handle(@PathVariable String id, @RequestParam(defaultValue = "false") boolean fail) {
        log.info("gateway received request for {}", id);
        try {
            String result = client.get()
                    .uri("/orders/{id}?fail={fail}", id, fail)
                    .retrieve().body(String.class);
            log.info("gateway completed request for {}", id);
            return ResponseEntity.ok().header("Content-Type", "application/json").body(result);
        } catch (RestClientException e) {
            log.error("gateway: order service call failed for {}", id);
            return ResponseEntity.status(502).body(Map.of("service", "gateway", "error", "Downstream failure", "id", id));
        }
    }
}
