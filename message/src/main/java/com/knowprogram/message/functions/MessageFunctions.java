package com.knowprogram.message.functions;

import com.knowprogram.message.dto.AccountsMsgDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.function.Function;

// Plain Java functions. Spring Cloud Function composes them as "email|sms" (see application.yml),
// and Spring Cloud Stream binds the composed function to the broker (RabbitMQ in part 10, Kafka from part 11 on). No messaging code is needed here.
@Configuration
public class MessageFunctions {

    private static final Logger log = LoggerFactory.getLogger(MessageFunctions.class);

    // Returns the same DTO, so the next function (sms) gets it as input.
    @Bean
    public Function<AccountsMsgDto, AccountsMsgDto> email() {
        return accountsMsgDto -> {
            log.info("Sending email with the details: {}", accountsMsgDto);
            return accountsMsgDto;
        };
    }

    // Returns only the account number. Spring Cloud Stream publishes it to "communication-sent",
    // so accounts can mark the communication as sent.
    @Bean
    public Function<AccountsMsgDto, Long> sms() {
        return accountsMsgDto -> {
            log.info("Sending sms with the details: {}", accountsMsgDto);
            return accountsMsgDto.accountNumber();
        };
    }

}
