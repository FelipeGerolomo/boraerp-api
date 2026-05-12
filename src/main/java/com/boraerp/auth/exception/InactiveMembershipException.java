package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class InactiveMembershipException extends ApiException {

	public InactiveMembershipException() {
		super(HttpStatus.FORBIDDEN, "Inactive Membership", "No active company membership found for this user");
	}
}
