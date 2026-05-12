package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class InvalidCredentialsException extends ApiException {

	public InvalidCredentialsException() {
		super(HttpStatus.UNAUTHORIZED, "Invalid Credentials", "Invalid email or password");
	}
}
