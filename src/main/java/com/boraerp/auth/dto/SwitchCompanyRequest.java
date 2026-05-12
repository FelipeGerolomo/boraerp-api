package com.boraerp.auth.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record SwitchCompanyRequest(
	@NotNull UUID companyId
) {
}
