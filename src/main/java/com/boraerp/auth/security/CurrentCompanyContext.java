package com.boraerp.auth.security;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentCompanyContext {

	public Optional<AuthenticatedUser> getAuthenticatedUser() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
			return Optional.empty();
		}
		return Optional.of(user);
	}

	public UUID requireUserId() {
		return getAuthenticatedUser().orElseThrow().userId();
	}

	public UUID requireCompanyId() {
		return getAuthenticatedUser().orElseThrow().companyId();
	}
}
