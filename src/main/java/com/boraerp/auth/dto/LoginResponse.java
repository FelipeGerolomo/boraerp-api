package com.boraerp.auth.dto;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginResponse(
	boolean requiresCompanySelection,
	String accessToken,
	Instant expiresAt,
	String sessionToken,
	UserSummaryResponse user,
	CompanySummaryResponse company,
	List<CompanySummaryResponse> companies
) {
}
