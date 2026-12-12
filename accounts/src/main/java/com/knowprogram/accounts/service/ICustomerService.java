package com.knowprogram.accounts.service;

import com.knowprogram.accounts.dto.CustomerAllDetailsDto;

public interface ICustomerService {

    /**
     * @param mobileNumber  - Input Mobile Number
     * @param correlationId - Correlation ID value generated at the Edge server
     * @return Customer Details based on a given mobileNumber
     */
    CustomerAllDetailsDto fetchCustomerDetails(String mobileNumber, String correlationId);
}
