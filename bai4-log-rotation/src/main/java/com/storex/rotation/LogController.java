package com.storex.rotation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class LogController {
    private static final Logger log = LoggerFactory.getLogger(LogController.class);

    @PostMapping("/demo/generate")
    public ResponseEntity<Map<String, Object>> generate(@RequestParam(defaultValue = "3000") int lines) {
        if (lines < 1 || lines > 10000) {
            return ResponseEntity.badRequest().body(Map.of("error", "lines must be between 1 and 10000"));
        }
        String payload = "X".repeat(4096);
        for (int i = 0; i < lines; i++) {
            log.info("Demo record {} {}", i + 1, payload);
        }
        return ResponseEntity.ok(Map.of("generated", lines));
    }
}
