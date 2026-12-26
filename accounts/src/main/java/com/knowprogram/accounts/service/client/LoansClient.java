package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.LoansDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

// HTTP service client for the loans microservice. Spring creates the implementation at runtime.
// The base URL (lb://loans) comes from spring.http.serviceclient.loans.base-url in application.yml.
@HttpExchange("/api")
public interface LoansClient {

    @GetExchange(value = "/fetch", accept = "application/json")
    ResponseEntity<LoansDto> fetchLoanDetails(
            @RequestHeader("peoplebank-correlation-id") String correlationId,
            @RequestParam String mobileNumber);
}
