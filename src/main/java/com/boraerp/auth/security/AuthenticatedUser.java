package com.boraerp.auth.security;

import java.security.Principal;
import java.util.UUID;

import com.boraerp.auth.domain.TokenType;

public record AuthenticatedUser(
	UUID userId,
	UUID companyId,
	UUID sessionId,
	UUID tokenId,
	String email,
	TokenType tokenType
) implements Principal {

	@Override
	public String getName() {
		return userId.toString();
	}

	public boolean isCompanyScoped() {
		return companyId != null;
	}
}
