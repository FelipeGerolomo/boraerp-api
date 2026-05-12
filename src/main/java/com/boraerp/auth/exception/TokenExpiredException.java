package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class TokenExpiredException extends ApiException {

	public TokenExpiredException() {
		super(HttpStatus.UNAUTHORIZED, "Expired Token", "This token has expired");
	}
}
