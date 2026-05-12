package com.boraerp.auth.dto;

import java.time.Instant;

public record AuthTokenResponse(
	String accessToken,
	Instant expiresAt,
	UserSummaryResponse user,
	CompanySummaryResponse company
) {
}
