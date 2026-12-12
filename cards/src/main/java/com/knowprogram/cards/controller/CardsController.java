package com.knowprogram.cards.controller;

import com.knowprogram.cards.constants.CardsConstants;
import com.knowprogram.cards.dto.CardsDto;
import com.knowprogram.cards.dto.ContactDto;
import com.knowprogram.cards.dto.ErrorResponseDto;
import com.knowprogram.cards.dto.ResponseDto;
import com.knowprogram.cards.service.CardsService;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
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

@Tag(
    name = "CRUD REST APIs for Cards",
    description = "CRUD REST APIs for Cards to create, update, delete and fetch card details"
)
@RestController
@RequestMapping(path = "/api")
@Validated
@RequiredArgsConstructor
@EnableConfigurationProperties(ContactDto.class)
public class CardsController {

    private static final Logger logger = LoggerFactory.getLogger(CardsController.class);

    private final CardsService cardsService;
    private final Environment environment;
    private final ContactDto contactDto;

    // Old code: a @Value field is set once, at startup. /actuator/refresh does not update it,
    // so /api/build-info kept the old value. getBuildVersion() now reads Environment on each call.
    // @Value("${build.version:unknown}")
    // private String buildVersion;

    @Operation(
        summary = "Create Card REST API",
        description = "REST API to create new Card"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "HTTP Status CREATED"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @PostMapping("/create")
    public ResponseEntity<ResponseDto> createCard(
        @Valid
        @RequestParam
        @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile number must be 10 digits")
        String mobileNumber) {
        cardsService.createCard(mobileNumber);
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(new ResponseDto(CardsConstants.STATUS_201, CardsConstants.MESSAGE_201));
    }

    @Operation(
        summary = "Fetch Card Details REST API",
        description = "REST API to fetch card details based on a mobile number"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status OK"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @GetMapping("/fetch")
    public ResponseEntity<CardsDto> fetchCardDetails(
        @RequestHeader("peoplebank-correlation-id") String correlationId,
        @RequestParam
        @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile number must be 10 digits")
        String mobileNumber) {
        logger.debug("peoplebank-correlation-id found: {}", correlationId);
        CardsDto cardsDto = cardsService.fetchCard(mobileNumber);
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(cardsDto);
    }

    @Operation(
        summary = "Update Card Details REST API",
        description = "REST API to update card details based on a card number"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status OK"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @PutMapping("/update")
    public ResponseEntity<ResponseDto> updateCardDetails(@Valid @RequestBody CardsDto cardsDto) {
        boolean isUpdated = cardsService.updateCard(cardsDto);
        if (isUpdated) {
            return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ResponseDto(CardsConstants.STATUS_200, CardsConstants.MESSAGE_200));
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDto(CardsConstants.STATUS_500, CardsConstants.MESSAGE_500_UPDATE));
    }

    @Operation(
        summary = "Delete Card Details REST API",
        description = "REST API to delete Card details based on a mobile number"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status OK"),
        @ApiResponse(
            responseCode = "500",
            description = "HTTP Status Internal Server Error",
            content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))
        )
    })
    @DeleteMapping("/delete")
    public ResponseEntity<ResponseDto> deleteCardDetails(
        @RequestParam
        @Pattern(regexp = "(^$|[0-9]{10})", message = "Mobile number must be 10 digits")
        String mobileNumber) {
        boolean isDeleted = cardsService.deleteCard(mobileNumber);
        if (isDeleted) {
            return ResponseEntity
                .status(HttpStatus.OK)
                .body(new ResponseDto(CardsConstants.STATUS_200, CardsConstants.MESSAGE_200));
        }
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ResponseDto(CardsConstants.STATUS_500, CardsConstants.MESSAGE_500_DELETE));
    }

    @Operation(
        summary = "Get Build Version REST API",
        description = "REST API to get the build version from the config server"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status OK")
    })
    // Bulkhead: at most 2 calls run at the same time (see resilience4j.bulkhead in application.yml).
    // A 3rd concurrent call does not wait; it gets getBuildInfoFallback() at once.
    @Bulkhead(name = "getBuildInfo", fallbackMethod = "getBuildInfoFallback")
    @GetMapping("/build-info")
    public ResponseEntity<String> getBuildVersion() throws InterruptedException {
        logger.debug("getBuildVersion() method invoked");
        Thread.sleep(6000); // Like the course: a slow call, so the limit of 2 is easy to reach in a demo.
        return ResponseEntity
            .status(HttpStatus.OK)
            // Old code: .body(buildVersion);
            .body(environment.getProperty("build.version", "unknown"));
    }

    public ResponseEntity<String> getBuildInfoFallback(Throwable throwable) {
        logger.debug("getBuildInfoFallback() method invoked");
        return ResponseEntity
            .status(HttpStatus.OK)
            .body("GetBuildInfo API Fallback - Too many concurrent requests, please try again later!!!");
    }

    @Operation(
        summary = "Get Java Version REST API",
        description = "REST API to get the JAVA_HOME environment variable"
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "HTTP Status OK")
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
        @ApiResponse(responseCode = "200", description = "HTTP Status OK")
    })
    @GetMapping("/contact-info")
    public ResponseEntity<ContactDto> getContactInfo() {
        return ResponseEntity
            .status(HttpStatus.OK)
            .body(contactDto);
    }
}
