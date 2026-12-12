package com.knowprogram.message.dto;

/**
 * The event accounts publishes after it creates an account.
 * It must have the same fields as accounts' AccountsMsgDto, because Spring Cloud Stream
 * sends it as JSON and maps the JSON back to this record by field name.
 */
public record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber) {
}
