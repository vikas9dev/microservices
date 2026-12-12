package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.LoansDto;
import org.springframework.cloud.client.circuitbreaker.httpservice.HttpServiceFallback;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

// Fallback for the "loans" HTTP service group. When the loans call fails, or its circuit
// breaker is OPEN, Spring calls the method here with the same name and parameters.
// Returning null lets fetchCustomerDetails() still answer with account data only.
@Component
@HttpServiceFallback(value = LoansFallback.class, group = "loans")
public class LoansFallback {

    public ResponseEntity<LoansDto> fetchLoanDetails(String correlationId, String mobileNumber) {
        return null;
    }
}
