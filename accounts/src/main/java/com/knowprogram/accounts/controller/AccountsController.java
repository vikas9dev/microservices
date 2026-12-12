package com.knowprogram.accounts.controller;

import com.knowprogram.accounts.constants.AccountConstants;
import com.knowprogram.accounts.dto.AccountsContactDto;
import com.knowprogram.accounts.dto.CustomerDTO;
import com.knowprogram.accounts.dto.ErrorResponseDTO;
import com.knowprogram.accounts.dto.ResponseDTO;
import com.knowprogram.accounts.service.AccountService;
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

@Tag(
    name = "CRUD REST APIs for Accounts",
    description = "CRUD REST APIs for Accounts to create, update, delete and fetch account details"
)
@RestController
@RequestMapping("/api")
@Validated
@RequiredArgsConstructor
@EnableConfigurationProperties(AccountsContactDto.class)
public class AccountsController {

    private final AccountService accountService;
    private final Environment environment;
    private final AccountsContactDto contactDto;

    // Old code: a @Value field is set once, at startup. /actuator/refresh does not update it,
    // so /api/build-info kept the old value. getBuildVersion() now reads Environment on each call.
    // @Value("${build.version:unknown}")
    // private String buildVersion;

    @Operation(
        summary = "Create Account REST API",
        description = "REST API to create new Customer & Account"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "HTTP Status 201 - Created"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status 500 - Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDTO.class))
        )
    })
    @PostMapping("/create")
    public ResponseEntity<ResponseDTO> createAccount(@Valid @RequestBody CustomerDTO customerDTO) {
        accountService.createAccount(customerDTO);
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(new ResponseDTO(AccountConstants.STATUS_201, AccountConstants.MESSAGE_201));
    }

    @Operation(
        summary = "Fetch Account REST API",
        description = "REST API to fetch account details"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status 500 - Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDTO.class))
        )
    })
    @GetMapping("/fetch")
    public ResponseEntity<CustomerDTO> fetchAccountDetails(
        @RequestParam
        @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile Number must be 10 digits")
        String mobileNumber) {
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(accountService.fetchAccount(mobileNumber));
    }

    @Operation(
        summary = "Update Account REST API",
        description = "REST API to update existing Customer & Account"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status 500 - Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDTO.class))
        )
    })
    @PutMapping("/update")
    public ResponseEntity<ResponseDTO> updateAccount(@Valid @RequestBody CustomerDTO customerDTO) {
        boolean isUpdated = accountService.updateAccount(customerDTO);
        if (isUpdated) {
            return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ResponseDTO(AccountConstants.STATUS_200, AccountConstants.MESSAGE_200));
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDTO(AccountConstants.STATUS_500, AccountConstants.MESSAGE_500_UPDATE));
    }

    @Operation(
        summary = "Delete Account REST API",
        description = "REST API to delete existing Customer & Account"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status 200 - OK"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status 500 - Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDTO.class))
        )
    })
    @DeleteMapping("/delete")
    public ResponseEntity<ResponseDTO> deleteAccount(
        @RequestParam
        @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile Number must be 10 digits")
        String mobileNumber) {
        boolean isDeleted = accountService.deleteAccount(mobileNumber);
        if (isDeleted) {
            return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ResponseDTO(AccountConstants.STATUS_200, AccountConstants.MESSAGE_200));
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDTO(AccountConstants.STATUS_500, AccountConstants.MESSAGE_500_DELETE));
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
    public ResponseEntity<AccountsContactDto> getContactInfo() {
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(contactDto);
    }
}
