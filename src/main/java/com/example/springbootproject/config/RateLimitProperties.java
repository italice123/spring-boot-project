package com.example.springbootproject.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bound from app.rate-limit in application.yml.
 *
 * @param enabled    turns the filter off entirely — handy for tests and local work
 * @param capacity   how many requests are allowed per period
 * @param period     how long a caller that ran out has to wait for the full quota back
 * @param headerName header carrying the API key that requests are counted against
 * @param redisUrl   where the buckets live
 * @param redisTimeout how long to wait on Redis before giving up and failing open —
 *                     Lettuce would otherwise wait a full minute
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        long capacity,
        Duration period,
        String headerName,
        String redisUrl,
        Duration redisTimeout) {
}
