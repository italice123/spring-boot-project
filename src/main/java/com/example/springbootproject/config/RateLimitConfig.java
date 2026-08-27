package com.example.springbootproject.config;

import com.example.springbootproject.common.RateLimitFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires Bucket4j to Redis.
 *
 * Nothing here is created when app.rate-limit.enabled is false, so a machine without
 * Redis can still run the app.
 */
@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
@ConditionalOnProperty(prefix = "app.rate-limit", name = "enabled", havingValue = "true")
public class RateLimitConfig {

    /**
     * A raw Lettuce client, not the one Spring Data Redis would build: bucket4j-lettuce
     * talks to Redis directly and needs byte[] keys and values.
     */
    @Bean(destroyMethod = "shutdown")
    public RedisClient rateLimitRedisClient(RateLimitProperties properties) {
        return RedisClient.create(RedisURI.create(properties.redisUrl()));
    }

    /**
     * Buckets are stored under String keys for readability (`redis-cli keys 'ratelimit:*'`
     * shows something meaningful); withMapper does the byte[] conversion.
     *
     * The expiration strategy is what keeps Redis from filling up with callers that showed
     * up once and never came back: a full bucket is indistinguishable from one that never
     * existed, so it can be dropped as soon as it would have refilled completely.
     */
    @Bean
    public ProxyManager<String> rateLimitProxyManager(RedisClient redisClient, RateLimitProperties properties) {
        return Bucket4jLettuce.casBasedBuilder(redisClient)
                .expirationAfterWrite(
                        ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(properties.period()))
                // Without this a hung Redis would hold every write request for Lettuce's
                // default minute, which is the opposite of failing open
                .requestTimeout(properties.redisTimeout())
                .build()
                .withMapper(key -> key.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Registered as a plain Filter bean, which Spring Boot maps to every request. The
     * filter itself decides that only POST and PUT are worth a Redis round trip.
     */
    @Bean
    public RateLimitFilter rateLimitFilter(ProxyManager<String> proxyManager,
                                           BucketConfiguration bucketConfiguration,
                                           RateLimitProperties properties,
                                           ObjectMapper objectMapper) {
        return new RateLimitFilter(proxyManager, bucketConfiguration, properties, objectMapper);
    }

    /** One bucket shape for every caller — 100 tokens handed back all at once every minute. */
    @Bean
    public BucketConfiguration rateLimitBucketConfiguration(RateLimitProperties properties) {
        return BucketConfiguration.builder()
                .addLimit(limit -> limit
                        .capacity(properties.capacity())
                        .refillIntervally(properties.capacity(), properties.period()))
                .build();
    }
}
