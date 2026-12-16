package com.neelkanthgym.crm.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.List;

/**
 * In-process caches (single instance deployment). Each cache is declared explicitly with its own
 * size and time-to-live. Move to a shared cache only if the app is ever scaled to many instances.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String STAFF_PRINCIPALS = "staffPrincipals";

    @Bean
    CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                new CaffeineCache(STAFF_PRINCIPALS, Caffeine.newBuilder()
                        .maximumSize(2_000)
                        .expireAfterWrite(Duration.ofSeconds(30))
                        .recordStats()
                        .build())));
        return manager;
    }
}
