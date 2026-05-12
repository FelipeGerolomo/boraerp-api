package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class InvalidCompanyAccessException extends ApiException {

	public InvalidCompanyAccessException() {
		super(HttpStatus.FORBIDDEN, "Invalid Company Access", "User cannot access the requested company");
	}
}
