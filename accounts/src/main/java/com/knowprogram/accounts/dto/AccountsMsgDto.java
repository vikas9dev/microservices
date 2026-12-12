package com.knowprogram.accounts.dto;

/**
 * The event accounts publishes after it creates an account. The message service reads it
 * to send the welcome email and SMS. A record fits here: the event is never changed after it is built.
 *
 * @param accountNumber the new account number
 * @param name          customer name
 * @param email         customer email
 * @param mobileNumber  customer mobile number
 */
public record AccountsMsgDto(Long accountNumber, String name, String email, String mobileNumber) {
}
