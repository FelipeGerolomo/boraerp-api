package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class TokenRevokedException extends ApiException {

	public TokenRevokedException() {
		super(HttpStatus.UNAUTHORIZED, "Revoked Token", "This token has been revoked");
	}
}
