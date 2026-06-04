package com.avaya.eproject.iso.sow.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Caffeine-backed Spring Cache (plan §3.6). Caches content fragments, offer metadata,
 * and SOW language labels — the legacy {@code requestData.dataCache.content} and
 * {@code offerCache}/{@code offerQuestionCache} maps.
 */
@Configuration
public class CacheConfig {

    public static final String CONTENT_CACHE = "contentFragments";
    public static final String OFFER_CACHE = "offerMetadata";
    public static final String SOW_LANGUAGE_CACHE = "sowLanguage";

    @Bean
    CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(
                CONTENT_CACHE, OFFER_CACHE, SOW_LANGUAGE_CACHE);
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(Duration.ofHours(6)));
        return manager;
    }
}
