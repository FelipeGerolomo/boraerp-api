package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class InvalidTokenException extends ApiException {

	public InvalidTokenException(String detail) {
		super(HttpStatus.UNAUTHORIZED, "Invalid Token", detail);
	}
}
