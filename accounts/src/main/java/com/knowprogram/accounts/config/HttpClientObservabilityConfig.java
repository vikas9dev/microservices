package com.knowprogram.accounts.config;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.observation.ObservationRestClientCustomizer;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.observation.ClientRequestObservationConvention;
import org.springframework.http.client.observation.DefaultClientRequestObservationConvention;

import java.util.concurrent.Executors;

// Keeps one trace across accounts -> loans and accounts -> cards.
@Configuration
public class HttpClientObservabilityConfig {

    // Observe the RestClient behind the HTTP service clients (LoansClient, CardsClient).
    // Each call becomes a child span and sends the traceparent header to loans and cards.
    @Bean
    RestClientCustomizer tracingRestClientCustomizer(ObservationRegistry observationRegistry) {
        ClientRequestObservationConvention convention = new DefaultClientRequestObservationConvention();
        return new ObservationRestClientCustomizer(observationRegistry, convention);
    }

    // The circuit breaker runs each call on a thread from its own pool. Without this wrapper
    // that thread has no trace context, so the call to loans or cards starts a new trace.
    // ContextExecutorService copies the context (traceId, spanId, MDC) to the pool thread.
    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> contextPropagatingExecutorCustomizer() {
        ContextSnapshotFactory snapshotFactory = ContextSnapshotFactory.builder().build();
        return factory -> factory.configureExecutorService(
                ContextExecutorService.wrap(Executors.newCachedThreadPool(), snapshotFactory));
    }
}
