package com.boraerp.auth.security;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import lombok.Getter;
import lombok.Setter;

@ConfigurationProperties(prefix = "auth")
@Validated
@Getter
@Setter
public class AuthProperties {

	private String jwtSecret = "change-this-development-secret-key-with-32-plus-bytes";

	private String issuer = "boraerp-api";

	private Duration sessionTokenTtl = Duration.ofMinutes(10);

	private Duration accessTokenTtl = Duration.ofHours(24);

	private List<String> allowedOrigins = List.of("*");

	private List<String> allowedMethods = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");

	private List<String> allowedHeaders = List.of("*");
}
