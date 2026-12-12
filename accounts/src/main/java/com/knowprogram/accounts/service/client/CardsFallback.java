package com.knowprogram.accounts.service.client;

import com.knowprogram.accounts.dto.CardsDto;
import org.springframework.cloud.client.circuitbreaker.httpservice.HttpServiceFallback;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

// Fallback for the "cards" HTTP service group. When the cards call fails, or its circuit
// breaker is OPEN, Spring calls the method here with the same name and parameters.
// Returning null lets fetchCustomerDetails() still answer with account data only.
@Component
@HttpServiceFallback(value = CardsFallback.class, group = "cards")
public class CardsFallback {

    public ResponseEntity<CardsDto> fetchCardDetails(String correlationId, String mobileNumber) {
        return null;
    }
}
