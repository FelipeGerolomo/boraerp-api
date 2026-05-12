package com.boraerp.auth.dto;

import java.util.UUID;

public record UserSummaryResponse(
	UUID id,
	String firstName,
	String lastName,
	String email
) {
}
