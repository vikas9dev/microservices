package com.knowprogram.gatewayserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.LocalDateTime;

@SpringBootApplication
@EnableDiscoveryClient
public class GatewayserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayserverApplication.class, args);
    }

    // Custom routes: /peoplebank/<service>/** goes to http://<service>:<port>, without the prefix.
    // From part 14 the URI is the Kubernetes Service name and port, not lb://<SERVICE>:
    // the Kubernetes Service spreads the requests over the pods (server-side load balancing).
    // Note: LocalDateTime.now() runs once, when this bean is built. So X-Response-Time always shows
    // the gateway's start time, not the time of each response.
    // Each route also gets one resilience pattern:
    //   accounts -> circuit breaker with a fallback URI
    //   loans    -> retry (GET only, with backoff)
    //   cards    -> Redis rate limiter
    @Bean
    public RouteLocator peopleBankRouteConfig(RouteLocatorBuilder builder) {
        return builder.routes()
            .route("accounts_route", p -> p
                .path("/peoplebank/accounts/**")
                .filters(f -> f
                    .rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}")
                    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString())
                    .circuitBreaker(config -> config
                        .setName("accountsCircuitBreaker")
                        .setFallbackUri("forward:/contactSupport")))
                .uri("http://accounts:8080"))
            .route("loans_route", p -> p
                .path("/peoplebank/loans/**")
                .filters(f -> f
                    .rewritePath("/peoplebank/loans/(?<segment>.*)", "/${segment}")
                    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString())
                    .retry(retryConfig -> retryConfig
                        .setRetries(3)
                        // Retry only GET: it reads data, so calling it again is safe (idempotent).
                        .setMethods(HttpMethod.GET)
                        // firstBackoff 100 ms, maxBackoff 1000 ms, factor 2: waits 100, 200, 400 ms.
                        // Gateway 5.1 computes each wait as firstBackoff x factor^n, capped at maxBackoff.
                        // The course passes a 4th argument (basedOnPreviousValue); 5.1 no longer has it.
                        .setBackoff(Duration.ofMillis(100), Duration.ofMillis(1000), 2)))
                .uri("http://loans:8090"))
            .route("cards_route", p -> p
                .path("/peoplebank/cards/**")
                .filters(f -> f
                    .rewritePath("/peoplebank/cards/(?<segment>.*)", "/${segment}")
                    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString())
                    .requestRateLimiter(config -> config
                        .setRateLimiter(redisRateLimiter())
                        .setKeyResolver(userKeyResolver())))
                .uri("http://cards:9000"))
            .build();
    }

    // Token bucket in Redis: replenishRate 1 token per second, burstCapacity 1, each request costs 1 token.
    // Over the limit, the gateway answers 429 Too Many Requests.
    @Bean
    public RedisRateLimiter redisRateLimiter() {
        return new RedisRateLimiter(1, 1, 1);
    }

    // One bucket per user: the "user" request header, or "anonymous" when it is missing.
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> Mono.justOrEmpty(exchange.getRequest().getHeaders().getFirst("user"))
            .defaultIfEmpty("anonymous");
    }
}
