package com.karaokeanything.backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app")
public record AppProperties(@Valid Jwt jwt, @Valid Separator separator, @Valid Processing processing) {

	public record Jwt(
			// HS256 needs a key of at least 256 bits
			@NotBlank @Size(min = 32, message = "must be at least 32 characters") String secret,
			@NotNull Duration ttl) {
	}

	public record Separator(@NotNull URI url, @NotNull Duration readTimeout) {
	}

	public record Processing(
			boolean enabled,
			@NotNull Duration pollInterval,
			@Positive int maxAttempts,
			@NotNull Duration retryDelay) {
	}
}
