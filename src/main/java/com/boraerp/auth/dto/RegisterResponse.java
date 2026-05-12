package com.boraerp.auth.dto;

import java.util.UUID;

public record RegisterResponse(
	UUID userId,
	UUID companyId,
	String message
) {
}
