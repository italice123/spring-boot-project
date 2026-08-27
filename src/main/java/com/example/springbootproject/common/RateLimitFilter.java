package com.example.springbootproject.common;

import com.example.springbootproject.config.RateLimitProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Caps writes at the quota configured under app.rate-limit, counted per caller in Redis
 * so every instance of the app shares one budget.
 *
 * Reads are not limited: only POST and PUT go through here.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> LIMITED_METHODS = Set.of(HttpMethod.POST.name(), HttpMethod.PUT.name());

    private static final String LIMIT_HEADER = "X-RateLimit-Limit";
    private static final String REMAINING_HEADER = "X-RateLimit-Remaining";

    private final ProxyManager<String> proxyManager;
    private final BucketConfiguration bucketConfiguration;
    private final RateLimitProperties properties;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(ProxyManager<String> proxyManager,
                           BucketConfiguration bucketConfiguration,
                           RateLimitProperties properties,
                           ObjectMapper objectMapper) {
        this.proxyManager = proxyManager;
        this.bucketConfiguration = bucketConfiguration;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !LIMITED_METHODS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        ConsumptionProbe probe;
        try {
            probe = proxyManager.builder()
                    .build(resolveKey(request), bucketConfiguration)
                    .tryConsumeAndReturnRemaining(1);
        } catch (RuntimeException e) {
            // Fail open. Redis being unreachable is our problem, not the caller's, and it
            // must not take the whole API down. The catch is this wide because every path
            // from here into Lettuce throws unchecked.
            log.error("RateLimitFilter: Redis unavailable, letting the request through", e);
            chain.doFilter(request, response);
            return;
        }

        response.setHeader(LIMIT_HEADER, String.valueOf(properties.capacity()));

        if (probe.isConsumed()) {
            response.setHeader(REMAINING_HEADER, String.valueOf(probe.getRemainingTokens()));
            chain.doFilter(request, response);
            return;
        }

        reject(request, response, probe);
    }

    /**
     * The API key is the identity we count against. No key issuing exists yet, so a request
     * without the header falls back to its address — otherwise leaving the header out would
     * be a way around the limit rather than a way into a stricter one.
     */
    private String resolveKey(HttpServletRequest request) {
        String apiKey = request.getHeader(properties.headerName());
        if (apiKey != null && !apiKey.isBlank()) {
            return "ratelimit:apikey:" + apiKey;
        }
        return "ratelimit:ip:" + request.getRemoteAddr();
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, ConsumptionProbe probe)
            throws IOException {

        long retryAfterSeconds = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()));

        // The key itself is never logged: it identifies the caller
        log.warn("RateLimitFilter: {} {} rejected, retry after {}s",
                request.getMethod(), request.getRequestURI(), retryAfterSeconds);

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.TOO_MANY_REQUESTS);
        problem.setTitle("Too many requests");
        problem.setDetail("Rate limit of " + properties.capacity() + " requests per "
                + properties.period().toSeconds() + " seconds exceeded");
        problem.setInstance(URI.create(request.getRequestURI()));

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(REMAINING_HEADER, "0");
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
