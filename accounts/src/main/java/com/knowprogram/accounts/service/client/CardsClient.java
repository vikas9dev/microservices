package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.CardsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

// HTTP service client for the cards microservice. Spring creates the implementation at runtime.
// The base URL (lb://cards) comes from spring.http.serviceclient.cards.base-url in application.yml.
@HttpExchange("/api")
public interface CardsClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<CardsDto> fetchCardDetails(
            @RequestHeader("peoplebank-correlation-id") String correlationId,
            @RequestParam String mobileNumber);
}
