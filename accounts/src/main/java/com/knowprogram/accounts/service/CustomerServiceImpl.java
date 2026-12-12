package com.knowprogram.accounts.service;

import com.knowprogram.accounts.dto.AccountDTO;
import com.knowprogram.accounts.dto.CardsDto;
import com.knowprogram.accounts.dto.CustomerAllDetailsDto;
import com.knowprogram.accounts.dto.LoansDto;
import com.knowprogram.accounts.entity.Account;
import com.knowprogram.accounts.entity.Customer;
import com.knowprogram.accounts.exception.ResourceNotFoundException;
import com.knowprogram.accounts.mapper.AccountMapper;
import com.knowprogram.accounts.mapper.CustomerMapper;
import com.knowprogram.accounts.repository.AccountRepository;
import com.knowprogram.accounts.repository.CustomerRepository;
import com.knowprogram.accounts.service.client.CardsClient;
import com.knowprogram.accounts.service.client.LoansClient;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class CustomerServiceImpl implements ICustomerService {
    private AccountRepository accountRepository;
    private CustomerRepository customerRepository;
    private LoansClient loansClient;
    private CardsClient cardsClient;

    @Override
    public CustomerAllDetailsDto fetchCustomerDetails(String mobileNumber, String correlationId) {
        Customer customer =
                customerRepository.findByMobileNumber(mobileNumber).orElseThrow(() -> new ResourceNotFoundException(
                        "Customer", "mobileNumber", mobileNumber));
        Account account =
                accountRepository.findByCustomerId(customer.getCustomerId()).orElseThrow(() -> new ResourceNotFoundException("Account", "customerId", String.valueOf(customer.getCustomerId())));
        CustomerAllDetailsDto customerAllDetailsDto = CustomerMapper.mapToCustomerAllDetailsDto(customer,
                new CustomerAllDetailsDto());
        customerAllDetailsDto.setAccountDTO(AccountMapper.mapToAccountDTO(account, new AccountDTO()));

        ResponseEntity<LoansDto> loansDtoResponseEntity =
                loansClient.fetchLoanDetails(correlationId, mobileNumber);
        // null when LoansFallback answered (loans is down or its circuit breaker is OPEN).
        if (loansDtoResponseEntity != null) {
            customerAllDetailsDto.setLoansDto(loansDtoResponseEntity.getBody());
        }

        ResponseEntity<CardsDto> cardsDtoResponseEntity =
                cardsClient.fetchCardDetails(correlationId, mobileNumber);
        // null when CardsFallback answered.
        if (cardsDtoResponseEntity != null) {
            customerAllDetailsDto.setCardsDto(cardsDtoResponseEntity.getBody());
        }

        return customerAllDetailsDto;
    }
}
