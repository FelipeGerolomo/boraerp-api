package com.boraerp.auth.dto;

import java.util.UUID;

public record CompanySummaryResponse(
	UUID id,
	String name
) {
}
