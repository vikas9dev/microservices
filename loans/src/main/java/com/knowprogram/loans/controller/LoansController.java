package com.knowprogram.loans.controller;

import com.knowprogram.loans.constants.LoansConstants;
import com.knowprogram.loans.dto.ErrorResponseDto;
import com.knowprogram.loans.dto.LoansDto;
import com.knowprogram.loans.dto.ResponseDto;
import com.knowprogram.loans.service.LoansService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;

/**
 * @author Vikas
 * @since 1.0
 */
@Tag(
    name = "CRUD REST APIs for Loans",
    description = "CRUD REST APIs for Loans to create, update, delete and fetch loan details"
)
@RestController
@RequestMapping("/api")
@Validated
@RequiredArgsConstructor
public class LoansController {

    private final LoansService loansService;

    @Operation(
        summary = "Create Loan REST API",
        description = "REST API to create new Loan"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Loan created successfully"),
        @ApiResponse(
            responseCode = "500",
            description = "Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @PostMapping("/create")
    public ResponseEntity<ResponseDto> createLoan(
        @RequestParam
        @Pattern(regexp = "[0-9]{10}", message = "Mobile Number should be 10 digits")
        String mobileNumber) {
        loansService.createLoan(mobileNumber);
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(new ResponseDto(LoansConstants.STATUS_201, LoansConstants.MESSAGE_201));
    }

    @Operation(
        summary = "Fetch Loan REST API",
        description = "REST API to fetch loan details"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Loan details fetched successfully"),
        @ApiResponse(
            responseCode = "500",
            description = "Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @GetMapping("/fetch")
    public ResponseEntity<LoansDto> fetchLoanDetails(
        @RequestParam
        @Pattern(regexp = "[0-9]{10}", message = "Mobile Number should be 10 digits")
        String mobileNumber) {
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(loansService.fetchLoan(mobileNumber));
    }

    @Operation(
        summary = "Update Loan REST API",
        description = "REST API to update existing Loan"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Loan updated successfully"),
        @ApiResponse(
            responseCode = "500",
            description = "Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @PutMapping("/update")
    public ResponseEntity<ResponseDto> updateLoan(@RequestBody @Valid LoansDto loansDto) {
        boolean isUpdated = loansService.updateLoan(loansDto);
        if (isUpdated) {
            return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ResponseDto(LoansConstants.STATUS_200, LoansConstants.MESSAGE_200));
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDto(LoansConstants.STATUS_500, LoansConstants.MESSAGE_500_UPDATE));
    }

    @Operation(
        summary = "Delete Loan REST API",
        description = "REST API to delete existing Loan"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Loan deleted successfully"),
        @ApiResponse(
            responseCode = "500",
            description = "Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @DeleteMapping("/delete")
    public ResponseEntity<ResponseDto> deleteLoan(
        @RequestParam
        @Pattern(regexp = "[0-9]{10}", message = "Mobile Number should be 10 digits")
        String mobileNumber) {
        boolean isDeleted = loansService.deleteLoan(mobileNumber);
        if (isDeleted) {
            return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ResponseDto(LoansConstants.STATUS_200, LoansConstants.MESSAGE_200));
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDto(LoansConstants.STATUS_500, LoansConstants.MESSAGE_500_DELETE));
    }
}
