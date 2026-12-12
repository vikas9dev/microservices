package com.knowprogram.loans.controller;

import com.knowprogram.loans.constants.LoansConstants;
import com.knowprogram.loans.dto.ContactDto;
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
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
@EnableConfigurationProperties(ContactDto.class)
public class LoansController {

    private static final Logger logger = LoggerFactory.getLogger(LoansController.class);

    private final LoansService loansService;
    private final Environment environment;
    private final ContactDto contactDto;

    // Old code: a @Value field is set once, at startup. /actuator/refresh does not update it,
    // so /api/build-info kept the old value. getBuildVersion() now reads Environment on each call.
    // @Value("${build.version:unknown}")
    // private String buildVersion;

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
        @RequestHeader("peoplebank-correlation-id") String correlationId,
        @RequestParam
        @Pattern(regexp = "[0-9]{10}", message = "Mobile Number should be 10 digits")
        String mobileNumber) {
        logger.debug("peoplebank-correlation-id found: {}", correlationId);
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

    @Operation(
        summary = "Get Build Version REST API",
        description = "REST API to get the build version from the config server"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK")
    })
    @GetMapping("/build-info")
    public ResponseEntity<String> getBuildVersion() {
        return ResponseEntity
            .status(HttpStatus.OK)
            // Old code: .body(buildVersion);
            .body(environment.getProperty("build.version", "unknown"));
    }

    @Operation(
        summary = "Get Java Version REST API",
        description = "REST API to get the JAVA_HOME environment variable"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK")
    })
    @GetMapping("/java-version")
    public ResponseEntity<String> getJavaVersion() {
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(environment.getProperty("JAVA_HOME"));
    }

    @Operation(
        summary = "Get Contact Info REST API",
        description = "REST API to get the contact details from the config server"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK")
    })
    @GetMapping("/contact-info")
    public ResponseEntity<ContactDto> getContactInfo() {
        logger.debug("Invoked Loans contact-info API");
        // To see the gateway retry, throw new RuntimeException() here: the gateway
        // calls this API 4 times (1 + 3 retries) before it gives up.
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(contactDto);
    }
}
