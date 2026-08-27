package com.example.springbootproject.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import com.example.springbootproject.config.RateLimitProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.distributed.proxy.RemoteBucketBuilder;
import io.lettuce.core.RedisConnectionException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Unit tests for RateLimitFilter. Bucket4j is mocked all the way down, so nothing here
 * touches Redis — what is under test is the filter's decisions, not the token algorithm,
 * which is Bucket4j's own business.
 *
 * MockFilterChain records whether the request was passed on, which is the single most
 * important thing to assert: a rate limiter that rejects but still calls the chain, or
 * one that allows but does not, is broken in a way status codes alone would not reveal.
 */
@ExtendWith(MockitoExtension.class)
class RateLimitFilterTests {

    @Mock
    private ProxyManager<String> proxyManager;

    @Mock
    private RemoteBucketBuilder<String> bucketBuilder;

    @Mock
    private BucketProxy bucket;

    @Captor
    private ArgumentCaptor<String> keyCaptor;

    private static final long CAPACITY = 100;
    private static final Duration PERIOD = Duration.ofSeconds(60);

    private RateLimitFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private MockFilterChain chain;

    @BeforeEach
    void setUp() {
        RateLimitProperties properties = new RateLimitProperties(
                true, CAPACITY, PERIOD, "X-API-Key", "redis://localhost:6379", Duration.ofSeconds(1));
        filter = new RateLimitFilter(proxyManager, BucketConfiguration.builder()
                .addLimit(limit -> limit.capacity(CAPACITY).refillIntervally(CAPACITY, PERIOD))
                .build(), properties, new ObjectMapper());

        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        chain = new MockFilterChain();
    }

    @Nested
    @DisplayName("which requests are counted")
    class Scope {

        @Test
        @DisplayName("lets a GET through without touching Redis")
        void should_skipRateLimiting_whenMethodIsGet() throws Exception {
            // given
            request.setMethod("GET");
            request.setRequestURI("/api/users");

            // when
            filter.doFilter(request, response, chain);

            // then — reads are free, and paying a Redis round trip for them would be waste
            assertThat(chain.getRequest()).isNotNull();
            then(proxyManager).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("lets a DELETE through without touching Redis")
        void should_skipRateLimiting_whenMethodIsDelete() throws Exception {
            // given
            request.setMethod("DELETE");
            request.setRequestURI("/api/users/1");

            // when
            filter.doFilter(request, response, chain);

            // then
            assertThat(chain.getRequest()).isNotNull();
            then(proxyManager).shouldHaveNoInteractions();
        }

        @Test
        @DisplayName("counts a POST")
        void should_consumeToken_whenMethodIsPost() throws Exception {
            // given
            givenTokensLeft(99);
            request.setMethod("POST");
            request.setRequestURI("/api/users");

            // when
            filter.doFilter(request, response, chain);

            // then
            then(bucket).should().tryConsumeAndReturnRemaining(1);
        }

        @Test
        @DisplayName("counts a PUT")
        void should_consumeToken_whenMethodIsPut() throws Exception {
            // given
            givenTokensLeft(99);
            request.setMethod("PUT");
            request.setRequestURI("/api/users/1");

            // when
            filter.doFilter(request, response, chain);

            // then
            then(bucket).should().tryConsumeAndReturnRemaining(1);
        }
    }

    @Nested
    @DisplayName("who the quota belongs to")
    class Identity {

        @Test
        @DisplayName("counts against the API key when the header is present")
        void should_countAgainstApiKey_whenHeaderIsPresent() throws Exception {
            // given
            givenTokensLeft(99);
            request.setMethod("POST");
            request.setRequestURI("/api/users");
            request.addHeader("X-API-Key", "key-abc");
            request.setRemoteAddr("203.0.113.7");

            // when
            filter.doFilter(request, response, chain);

            // then — the key wins over the address, so one caller behind a shared address
            // cannot drain everybody else's quota
            assertThat(keyCaptor.getValue()).isEqualTo("ratelimit:apikey:key-abc");
        }

        @Test
        @DisplayName("falls back to the caller address when no API key is sent")
        void should_countAgainstIp_whenApiKeyIsMissing() throws Exception {
            // given
            givenTokensLeft(99);
            request.setMethod("POST");
            request.setRequestURI("/api/users");
            request.setRemoteAddr("203.0.113.7");

            // when
            filter.doFilter(request, response, chain);

            // then — without the fallback, leaving the header out would be a way around
            // the limit instead of a way into one
            assertThat(keyCaptor.getValue()).isEqualTo("ratelimit:ip:203.0.113.7");
        }

        @Test
        @DisplayName("falls back to the caller address when the API key is blank")
        void should_countAgainstIp_whenApiKeyIsBlank() throws Exception {
            // given
            givenTokensLeft(99);
            request.setMethod("POST");
            request.setRequestURI("/api/users");
            request.addHeader("X-API-Key", "   ");
            request.setRemoteAddr("203.0.113.7");

            // when
            filter.doFilter(request, response, chain);

            // then
            assertThat(keyCaptor.getValue()).isEqualTo("ratelimit:ip:203.0.113.7");
        }
    }

    @Nested
    @DisplayName("the decision")
    class Decision {

        @Test
        @DisplayName("passes the request on and reports the remaining quota when a token is available")
        void should_passRequestOn_whenTokenIsAvailable() throws Exception {
            // given
            givenTokensLeft(87);
            request.setMethod("POST");
            request.setRequestURI("/api/users");

            // when
            filter.doFilter(request, response, chain);

            // then
            assertThat(chain.getRequest()).isNotNull();
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
            assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("100");
            assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("87");
        }

        @Test
        @DisplayName("answers 429 without calling the controller when the bucket is empty")
        void should_answer429_whenBucketIsEmpty() throws Exception {
            // given — nothing left, 42 seconds until the bucket refills
            givenNoTokensLeft(TimeUnit.SECONDS.toNanos(42));
            request.setMethod("POST");
            request.setRequestURI("/api/users");

            // when
            filter.doFilter(request, response, chain);

            // then — the chain is what actually protects the service: a 429 that still ran
            // the controller would have limited nothing
            assertThat(chain.getRequest()).isNull();
            assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
            assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("0");
            assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("42");
            assertThat(response.getContentAsString())
                    .contains("\"status\":429")
                    .contains("Too many requests")
                    .contains("100 requests per 60 seconds");
        }

        @Test
        @DisplayName("rounds Retry-After up to a full second rather than telling the caller zero")
        void should_reportAtLeastOneSecond_whenRefillIsLessThanASecondAway() throws Exception {
            // given — 400ms left, which truncates to 0 seconds
            givenNoTokensLeft(TimeUnit.MILLISECONDS.toNanos(400));
            request.setMethod("POST");
            request.setRequestURI("/api/users");

            // when
            filter.doFilter(request, response, chain);

            // then — "Retry-After: 0" invites an immediate retry that is guaranteed to fail
            assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        }

        @Test
        @DisplayName("passes the request on when Redis is unavailable")
        void should_passRequestOn_whenRedisIsUnavailable() throws Exception {
            // given
            givenBucket();
            willThrow(new RedisConnectionException("connection refused"))
                    .given(bucket).tryConsumeAndReturnRemaining(1);
            request.setMethod("POST");
            request.setRequestURI("/api/users");

            // when
            filter.doFilter(request, response, chain);

            // then — fail open: our infrastructure being down is not the caller's fault,
            // and a broken rate limiter must not become a broken API
            assertThat(chain.getRequest()).isNotNull();
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
            assertThat(response.getHeader("X-RateLimit-Limit")).isNull();
        }
    }

    /**
     * Stubbed here rather than in setUp so that strict stubs still fail a test which was
     * supposed to skip Redis entirely but reached for a bucket anyway.
     */
    private void givenBucket() {
        given(proxyManager.builder()).willReturn(bucketBuilder);
        given(bucketBuilder.build(keyCaptor.capture(), any(BucketConfiguration.class))).willReturn(bucket);
    }

    private void givenTokensLeft(long remaining) {
        givenBucket();
        given(bucket.tryConsumeAndReturnRemaining(1))
                .willReturn(ConsumptionProbe.consumed(remaining, PERIOD.toNanos()));
    }

    private void givenNoTokensLeft(long nanosToWaitForRefill) {
        givenBucket();
        given(bucket.tryConsumeAndReturnRemaining(1))
                .willReturn(ConsumptionProbe.rejected(0, nanosToWaitForRefill, PERIOD.toNanos()));
    }
}
