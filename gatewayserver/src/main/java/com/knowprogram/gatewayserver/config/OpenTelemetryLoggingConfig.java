package com.knowprogram.gatewayserver.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Logback creates the OpenTelemetry appender before Spring starts, so the appender has no
// OpenTelemetry SDK yet. When the app is ready, give it the SDK bean so logs go out over OTLP.
@Configuration
public class OpenTelemetryLoggingConfig {

    @Bean
    ApplicationListener<ApplicationReadyEvent> openTelemetryAppenderInstaller(OpenTelemetry openTelemetry) {
        return event -> OpenTelemetryAppender.install(openTelemetry);
    }
}
