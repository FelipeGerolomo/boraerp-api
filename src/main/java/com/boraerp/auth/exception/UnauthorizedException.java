package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class UnauthorizedException extends ApiException {

	public UnauthorizedException() {
		super(HttpStatus.UNAUTHORIZED, "Unauthorized", "Authentication is required for this operation");
	}
}
