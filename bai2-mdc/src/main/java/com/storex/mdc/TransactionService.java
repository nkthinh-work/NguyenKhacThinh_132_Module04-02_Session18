package com.storex.mdc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TransactionService {
    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    public boolean process(String id, boolean fail) {
        log.info("Validating transaction {}", id);
        if (fail) {
            log.error("Transaction Failed: {}", id);
            return false;
        }
        log.info("Transaction succeeded: {}", id);
        return true;
    }
}
