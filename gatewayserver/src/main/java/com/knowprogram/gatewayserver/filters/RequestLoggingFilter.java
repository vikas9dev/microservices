package com.knowprogram.gatewayserver.filters;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

// Logs each request when it enters the gateway and when it ends, with the time it took.
// Both log lines carry the traceId, so in Grafana they link to the trace of the request.
@Order(1)
@Component
public class RequestLoggingFilter implements GlobalFilter {

    private static final Logger logger = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startTimeMillis = System.currentTimeMillis();
        logger.info("Routing request {} {}", exchange.getRequest().getMethod(), exchange.getRequest().getURI());
        return chain.filter(exchange).doFinally(signalType -> {
            long durationMillis = System.currentTimeMillis() - startTimeMillis;
            logger.info("Completed request {} {} with status {} in {} ms",
                    exchange.getRequest().getMethod(), exchange.getRequest().getURI(),
                    exchange.getResponse().getStatusCode(), durationMillis);
        });
    }
}
