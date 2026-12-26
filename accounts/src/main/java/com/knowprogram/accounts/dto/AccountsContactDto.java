package com.knowprogram.accounts.dto;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "accounts")
@Setter
@Getter
public class AccountsContactDto {
    private String message;
    private Map<String, String> contactDetails;
    private List<String> onCallSupport;
}

// using Record
//@ConfigurationProperties(prefix = "accounts")
//public record AccountsContactDto (String message, Map<String, String> contactDetails, List<String> onCallSupport) {}
// Limitation:- 💡 A record is bound once, through its constructor. So /actuator/refresh cannot update it later. 03_Refreshing_Configuration_at_Runtime.md changes it to a class with setters. That class is the final code in this repo.

// 1. A record needs @EnableConfigurationProperties. Do not put @Component on it — Spring binds a record through its constructor, not as a normal bean.
// 2. 💡 The video names the record AccountsContactInfoDto and puts @EnableConfigurationProperties on the main class. Our code puts it on the controller.
// For more details check:- doc/03_configuration/06_configuration_management/01_Config_Basics_Profiles_and_Externalizing.md
