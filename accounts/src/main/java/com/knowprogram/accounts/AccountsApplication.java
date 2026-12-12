package com.knowprogram.accounts;

import com.knowprogram.accounts.service.client.CardsClient;
import com.knowprogram.accounts.service.client.LoansClient;
import io.swagger.v3.oas.annotations.ExternalDocumentation;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.web.service.registry.ImportHttpServices;

@SpringBootApplication
@EnableDiscoveryClient
@ImportHttpServices(group = "loans", types = LoansClient.class)
@ImportHttpServices(group = "cards", types = CardsClient.class)
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
@OpenAPIDefinition(
    info = @Info(
        title = "Accounts Microservice Rest API Documentation",
        version = "1.0",
        description = "Documentation Accounts API v1.0",
        contact = @Contact(
            name = "Vaibhav",
            email = "example@gmail.com",
            url = "https://github.com/vikas9dev/microservices"
        ),
        license = @License(
            name = "Apache 2.0",
            url = "https://www.knowprogram.com/"
        )
    ),
    externalDocs = @ExternalDocumentation(
        url = "https://github.com/vikas9dev/microservices"
    )
)
public class AccountsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountsApplication.class, args);
    }

}
