package com.knowprogram.gatewayserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

import java.time.LocalDateTime;

@SpringBootApplication
public class GatewayserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayserverApplication.class, args);
    }

    // Custom routes: /peoplebank/<service>/** goes to lb://<SERVICE> (the Eureka name), without the prefix.
    // Note: LocalDateTime.now() runs once, when this bean is built. So X-Response-Time always shows
    // the gateway's start time, not the time of each response.
    @Bean
    public RouteLocator peopleBankRouteConfig(RouteLocatorBuilder builder) {
        return builder.routes()
            .route("accounts_route", p -> p
                .path("/peoplebank/accounts/**")
                .filters(f -> f
                    .rewritePath("/peoplebank/accounts/(?<segment>.*)", "/${segment}")
                    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString()))
                .uri("lb://ACCOUNTS"))
            .route("loans_route", p -> p
                .path("/peoplebank/loans/**")
                .filters(f -> f
                    .rewritePath("/peoplebank/loans/(?<segment>.*)", "/${segment}")
                    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString()))
                .uri("lb://LOANS"))
            .route("cards_route", p -> p
                .path("/peoplebank/cards/**")
                .filters(f -> f
                    .rewritePath("/peoplebank/cards/(?<segment>.*)", "/${segment}")
                    .addResponseHeader("X-Response-Time", LocalDateTime.now().toString()))
                .uri("lb://CARDS"))
            .build();
    }
}
