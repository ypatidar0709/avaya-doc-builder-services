package com.avaya.eproject.iso.sow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Programmatic transaction control. The lifecycle preserves the legacy boundary explicitly:
 * AUTH wraps its pipeline in a transaction; SOW/DOS do not. The result-code write-back runs in its
 * own transaction after the pipeline (legacy "rollback() then setResponse").
 */
@Configuration
public class TransactionConfig {

    @Bean
    TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }
}
