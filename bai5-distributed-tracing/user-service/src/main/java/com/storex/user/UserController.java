package com.storex.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class UserController {
    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    @GetMapping("/users/{id}")
    public ResponseEntity<Map<String, String>> find(@PathVariable String id,
                                                     @RequestParam(defaultValue = "false") boolean fail) {
        log.info("User Service looking up user {}", id);
        if (fail) {
            log.error("User Service: database unavailable for {}", id);
            return ResponseEntity.status(500).body(Map.of("error", "Database unavailable"));
        }
        log.info("User Service found user {}", id);
        return ResponseEntity.ok(Map.of("id", id, "name", "Demo User"));
    }
}
