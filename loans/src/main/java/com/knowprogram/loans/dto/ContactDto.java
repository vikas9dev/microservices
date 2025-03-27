package com.knowprogram.loans.dto;

import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;


@ConfigurationProperties(prefix = "loans")
public record ContactDto(String message, Map<String, String> contactDetails, List<String> onCallSupport) {
}
