package com.boraerp.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.boraerp.auth.dto.AuthTokenResponse;
import com.boraerp.auth.dto.LoginRequest;
import com.boraerp.auth.dto.LoginResponse;
import com.boraerp.auth.dto.LogoutResponse;
import com.boraerp.auth.dto.RegisterRequest;
import com.boraerp.auth.dto.RegisterResponse;
import com.boraerp.auth.dto.SelectCompanyRequest;
import com.boraerp.auth.dto.SwitchCompanyRequest;
import com.boraerp.auth.exception.UnauthorizedException;
import com.boraerp.auth.security.AuthenticatedUser;
import com.boraerp.auth.security.CurrentCompanyContext;
import com.boraerp.auth.service.AuthenticationService;
import com.boraerp.auth.service.CompanySwitchService;
import com.boraerp.auth.service.RegistrationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final RegistrationService registrationService;
	private final AuthenticationService authenticationService;
	private final CompanySwitchService companySwitchService;
	private final CurrentCompanyContext currentCompanyContext;

	public AuthController(RegistrationService registrationService, AuthenticationService authenticationService,
			CompanySwitchService companySwitchService, CurrentCompanyContext currentCompanyContext) {
		this.registrationService = registrationService;
		this.authenticationService = authenticationService;
		this.companySwitchService = companySwitchService;
		this.currentCompanyContext = currentCompanyContext;
	}

	@PostMapping("/register")
	public ResponseEntity<RegisterResponse> register(@RequestBody @Valid RegisterRequest request) {
		RegisterResponse response = registrationService.register(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request, HttpServletRequest servletRequest) {
		LoginResponse response = authenticationService.login(request, extractIpAddress(servletRequest),
			extractUserAgent(servletRequest));
		return ResponseEntity.ok(response);
	}

	@PostMapping("/select-company")
	public ResponseEntity<AuthTokenResponse> selectCompany(@RequestBody @Valid SelectCompanyRequest request,
			HttpServletRequest servletRequest) {
		AuthTokenResponse response = authenticationService.selectCompany(request.sessionToken(), request.companyId(),
			extractIpAddress(servletRequest), extractUserAgent(servletRequest));
		return ResponseEntity.ok(response);
	}

	@PostMapping("/switch-company")
	public ResponseEntity<AuthTokenResponse> switchCompany(@RequestBody @Valid SwitchCompanyRequest request,
			HttpServletRequest servletRequest) {
		AuthenticatedUser authenticatedUser = currentCompanyContext.getAuthenticatedUser().orElseThrow(UnauthorizedException::new);
		AuthTokenResponse response = companySwitchService.switchCompany(authenticatedUser, request.companyId(),
			extractIpAddress(servletRequest), extractUserAgent(servletRequest));
		return ResponseEntity.ok(response);
	}

	@PostMapping("/logout")
	public ResponseEntity<LogoutResponse> logout() {
		AuthenticatedUser authenticatedUser = currentCompanyContext.getAuthenticatedUser().orElseThrow(UnauthorizedException::new);
		authenticationService.logout(authenticatedUser.tokenId());
		return ResponseEntity.ok(new LogoutResponse("Logout completed successfully"));
	}

	private String extractIpAddress(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			return forwarded.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}

	private String extractUserAgent(HttpServletRequest request) {
		return request.getHeader("User-Agent");
	}
}
