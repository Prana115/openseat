package io.github.prana115.openseat.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("openseat")
public record OpenSeatProperties(
        @NotBlank @Size(min = 32, message = "must be at least 32 characters") String tokenSecret,
        @NotBlank @Size(min = 8, message = "must be at least 8 characters") String organizerPassword,
        @NotBlank String publicUrl,
        @NotNull Duration sweepInterval) {}
