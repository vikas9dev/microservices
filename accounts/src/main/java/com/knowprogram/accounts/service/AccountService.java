package com.knowprogram.accounts.service;

import com.knowprogram.accounts.constants.AccountConstants;
import com.knowprogram.accounts.dto.AccountDTO;
import com.knowprogram.accounts.dto.AccountsMsgDto;
import com.knowprogram.accounts.dto.CustomerDTO;
import com.knowprogram.accounts.entity.Account;
import com.knowprogram.accounts.entity.Customer;
import com.knowprogram.accounts.exception.CustomerAlreadyExistsException;
import com.knowprogram.accounts.exception.ResourceNotFoundException;
import com.knowprogram.accounts.mapper.AccountMapper;
import com.knowprogram.accounts.mapper.CustomerMapper;
import com.knowprogram.accounts.repository.AccountRepository;
import com.knowprogram.accounts.repository.CustomerRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final Logger logger = LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accountRepository;

    private final CustomerRepository customerRepository;

    // Business metric: counter "accounts.operations" with tag operation=created/updated/deleted.
    // It goes to Prometheus (Mimir) over OTLP, so Grafana can chart how many accounts change.
    private final MeterRegistry meterRegistry;

    // Publishes events to a Spring Cloud Stream output binding from normal (non-function) code.
    private final StreamBridge streamBridge;

    /**
     * @param customerDTO
     */
    public void createAccount(CustomerDTO customerDTO) {
        Customer customer = CustomerMapper.mapToCustomer(customerDTO, new Customer());
        Optional<Customer> optionalCustomer = customerRepository.findByMobileNumber(customer.getMobileNumber());
        if (optionalCustomer.isPresent()) {
            logger.warn("Customer already registered with mobileNumber: {}", customer.getMobileNumber());
            throw new CustomerAlreadyExistsException(
                "Customer already exists with mobile number " + customer.getMobileNumber());
        }
        Customer savedCustomer = customerRepository.save(customer);
        Account newAccount = accountRepository.save(createNewAccount(savedCustomer));
        logger.debug("Created new account with accountNumber: {} for customerId: {}",
            newAccount.getAccountNumber(), savedCustomer.getCustomerId());
        meterRegistry.counter("accounts.operations", "operation", "created").increment();
        sendCommunication(newAccount, savedCustomer);
    }

    // Asks the message service to send the welcome email and SMS. The call is asynchronous:
    // the account is already saved, and the message service may run later.
    private void sendCommunication(Account account, Customer customer) {
        var accountsMsgDto = new AccountsMsgDto(account.getAccountNumber(),
            customer.getName(),
            customer.getEmail(),
            customer.getMobileNumber());
        logger.info("Sending communication request for the details: {}", accountsMsgDto);
        boolean result = streamBridge.send("sendCommunication-out-0", accountsMsgDto);
        logger.info("Is the communication request successfully triggered? {}", result);
    }

    private Account createNewAccount(Customer customer) {
        long randomAccNumber = ThreadLocalRandom.current().nextLong(1_000_000_000L, 10_000_000_000L);
        return Account.builder()
            .customerId(customer.getCustomerId())
            .accountNumber(randomAccNumber)
            .accountType(AccountConstants.SAVINGS)
            .branchAddress(AccountConstants.ADDRESS)
            .build();
    }

    /**
     * @param mobileNumber
     * @return
     */
    public CustomerDTO fetchAccount(String mobileNumber) {
        Customer customer = customerRepository.findByMobileNumber(mobileNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Customer", "mobileNumber", mobileNumber));
        Account account = accountRepository.findByCustomerId(customer.getCustomerId())
            .orElseThrow(() -> new ResourceNotFoundException("Account",
                "customerId",
                String.valueOf(customer.getCustomerId())));

        CustomerDTO customerDTO = CustomerMapper.mapToCustomerDTO(customer, new CustomerDTO());
        AccountDTO accountDTO = AccountMapper.mapToAccountDTO(account, new AccountDTO());
        customerDTO.setAccountDTO(accountDTO);

        return customerDTO;
    }

    public boolean updateAccount(CustomerDTO customerDTO) {
        boolean isUpdated = false;
        AccountDTO accountDTO = customerDTO.getAccountDTO();
        if (accountDTO != null) {
            logger.debug("Updating account with accountNumber: {}", accountDTO.getAccountNumber());
            Account account = accountRepository.findById(accountDTO.getAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Account",
                    "accountNumber",
                    String.valueOf(accountDTO.getAccountNumber())));
            AccountMapper.mapToAccount(accountDTO, account);
            account = accountRepository.save(account);

            Long customerId = account.getCustomerId();
            Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", "customerId", String.valueOf(customerId)));
            CustomerMapper.mapToCustomer(customerDTO, customer);
            customerRepository.save(customer);
            isUpdated = true;
            // The course counts every update call; here only a real update is counted.
            meterRegistry.counter("accounts.operations", "operation", "updated").increment();
        }
        return isUpdated;
    }

    public boolean deleteAccount(String mobileNumber) {
        Customer customer = customerRepository.findByMobileNumber(mobileNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Customer", "mobileNumber", mobileNumber));
        accountRepository.deleteByCustomerId(customer.getCustomerId());
        customerRepository.deleteById(customer.getCustomerId());
        logger.debug("Deleted account and customer records for customerId: {}", customer.getCustomerId());
        meterRegistry.counter("accounts.operations", "operation", "deleted").increment();
        return true;
    }

    /**
     * Marks that the email and SMS for this account were sent.
     * Called by the updateCommunication consumer when the message service replies.
     *
     * @param accountNumber the account to update
     * @return true if the account was updated
     */
    public boolean updateCommunicationStatus(Long accountNumber) {
        boolean isUpdated = false;
        if (accountNumber != null) {
            Account account = accountRepository.findById(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account",
                    "accountNumber",
                    String.valueOf(accountNumber)));
            account.setCommunicationSw(true);
            accountRepository.save(account);
            logger.debug("Communication status updated for accountNumber: {}", accountNumber);
            isUpdated = true;
        }
        return isUpdated;
    }
}
