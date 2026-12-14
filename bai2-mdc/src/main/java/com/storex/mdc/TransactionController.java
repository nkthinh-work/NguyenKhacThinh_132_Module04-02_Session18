package com.storex.mdc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class TransactionController {
    private static final Logger log = LoggerFactory.getLogger(TransactionController.class);
    private final TransactionService transactions;
    public TransactionController(TransactionService transactions) {
        this.transactions = transactions;
    }

    @GetMapping("/transactions/{id}")
    public ResponseEntity<Map<String, String>> process(@PathVariable String id,
                                                       @RequestParam(defaultValue = "false") boolean fail) {
        log.info("Received transaction {}", id);
        boolean success = transactions.process(id, fail);
        log.info("Finished transaction {}", id);
        return ResponseEntity.status(success ? 200 : 500)
                .body(Map.of("id", id, "status", success ? "SUCCESS" : "FAILED"));
    }
}
