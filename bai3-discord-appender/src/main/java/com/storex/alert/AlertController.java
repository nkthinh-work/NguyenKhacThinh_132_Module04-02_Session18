package com.storex.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class AlertController {
    private static final Logger log = LoggerFactory.getLogger(AlertController.class);

    @PostMapping("/demo/error")
    public ResponseEntity<Map<String, String>> error() {
        log.error("Lỗi DB");
        return ResponseEntity.status(500).body(Map.of("status", "ERROR"));
    }

    @PostMapping("/demo/info")
    public Map<String, String> info() {
        log.info("Database is healthy");
        return Map.of("status", "OK");
    }
}
