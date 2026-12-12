package com.knowprogram.loans.service;

import com.knowprogram.loans.constants.LoansConstants;
import com.knowprogram.loans.dto.LoansDto;
import com.knowprogram.loans.entity.Loans;
import com.knowprogram.loans.exception.LoanAlreadyExistException;
import com.knowprogram.loans.exception.ResourceNotFoundException;
import com.knowprogram.loans.mapper.LoansMapper;
import com.knowprogram.loans.repository.LoansRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Optional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LoansService {
    private static final Logger logger = LoggerFactory.getLogger(LoansService.class);

    private final LoansRepository loansRepository;

    // Business metric: counter "loans.operations" with tag operation=created/updated/deleted.
    private final MeterRegistry meterRegistry;

    public void createLoan(String mobileNumber) {
        Optional<Loans> optionalLoans = loansRepository.findByMobileNumber(mobileNumber);
        if (optionalLoans.isPresent()) {
            logger.warn("Loan already registered with mobileNumber: {}", mobileNumber);
            throw new LoanAlreadyExistException("Loan already exist for mobile number: " + mobileNumber);
        }
        Loans newLoan = loansRepository.save(createNewLoan(mobileNumber));
        logger.debug("Created new loan with loanNumber: {} for mobileNumber: {}",
            newLoan.getLoanNumber(), mobileNumber);
        meterRegistry.counter("loans.operations", "operation", "created").increment();
    }

    private Loans createNewLoan(String mobileNumber) {
        long randomLoanNumber = (long) (Math.random() * 900000000000L) + 100000000000L;
        return Loans.builder()
            .loanNumber(String.valueOf(randomLoanNumber))
            .mobileNumber(mobileNumber)
            .loanType(LoansConstants.HOME_LOAN)
            .totalLoan(LoansConstants.NEW_LOAN_LIMIT)
            .amountPaid(0)
            .outstandingAmount(LoansConstants.NEW_LOAN_LIMIT)
            .build();
    }

    public LoansDto fetchLoan(String mobileNumber) {
        Loans loans = loansRepository.findByMobileNumber(mobileNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Loan", "mobileNumber", mobileNumber));
        return LoansMapper.mapToLoansDto(loans, new LoansDto());

    }

    public Boolean updateLoan(LoansDto loansDto) {
        Loans loans = loansRepository.findByMobileNumber(loansDto.getMobileNumber())
            .orElseThrow(() -> new ResourceNotFoundException("Loan", "mobileNumber", loansDto.getMobileNumber()));
        LoansMapper.mapToLoans(loansDto, loans);
        loansRepository.save(loans);
        logger.debug("Updated loan with loanNumber: {}", loansDto.getLoanNumber());
        meterRegistry.counter("loans.operations", "operation", "updated").increment();
        return true;
    }

    public Boolean deleteLoan(String mobileNumber) {
        Loans loans = loansRepository.findByMobileNumber(mobileNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Loan", "mobileNumber", mobileNumber));
        loansRepository.delete(loans);
        logger.debug("Deleted loan with loanNumber: {}", loans.getLoanNumber());
        meterRegistry.counter("loans.operations", "operation", "deleted").increment();
        return true;
    }
}
