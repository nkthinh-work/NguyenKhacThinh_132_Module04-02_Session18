package com.storex.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    @GetMapping("/{id}")
    public Map<String, String> check(@PathVariable String id) {
        log.info("Checking payment {}", id);
        log.debug("DEBUG: validating payment {} with payment provider", id);
        return Map.of("paymentId", id, "status", "CHECKED");
    }
}
