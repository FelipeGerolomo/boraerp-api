package com.boraerp.auth.exception;

import org.springframework.http.HttpStatus;

import com.boraerp.common.exception.ApiException;

public class ResourceConflictException extends ApiException {

	public ResourceConflictException(String detail) {
		super(HttpStatus.CONFLICT, "Resource Conflict", detail);
	}
}
