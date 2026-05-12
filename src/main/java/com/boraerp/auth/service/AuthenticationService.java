package com.boraerp.auth.service;

import java.util.List;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.boraerp.auth.dto.AuthTokenResponse;
import com.boraerp.auth.dto.CompanySummaryResponse;
import com.boraerp.auth.dto.LoginRequest;
import com.boraerp.auth.dto.LoginResponse;
import com.boraerp.auth.exception.InactiveMembershipException;
import com.boraerp.auth.exception.InvalidCompanyAccessException;
import com.boraerp.auth.exception.InvalidCredentialsException;
import com.boraerp.auth.mapper.AuthMapper;
import com.boraerp.auth.security.AuthenticatedUser;
import com.boraerp.auth.service.TokenService.IssuedToken;
import com.boraerp.auth.service.TokenService.ValidatedToken;
import com.boraerp.company.domain.Company;
import com.boraerp.membership.domain.CompanyMember;
import com.boraerp.membership.repository.CompanyMemberRepository;
import com.boraerp.user.domain.User;
import com.boraerp.user.repository.UserRepository;

@Service
public class AuthenticationService {

	private static final String ACTIVE = "ACTIVE";

	private final UserRepository userRepository;
	private final CompanyMemberRepository companyMemberRepository;
	private final PasswordEncoder passwordEncoder;
	private final TokenService tokenService;
	private final AuthMapper authMapper;

	public AuthenticationService(UserRepository userRepository, CompanyMemberRepository companyMemberRepository,
			PasswordEncoder passwordEncoder, TokenService tokenService, AuthMapper authMapper) {
		this.userRepository = userRepository;
		this.companyMemberRepository = companyMemberRepository;
		this.passwordEncoder = passwordEncoder;
		this.tokenService = tokenService;
		this.authMapper = authMapper;
	}

	@Transactional
	public LoginResponse login(LoginRequest request, String ipAddress, String userAgent) {
		User user = userRepository.findByEmailIgnoreCase(request.email())
			.orElseThrow(InvalidCredentialsException::new);

		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new InvalidCredentialsException();
		}
		if (!ACTIVE.equals(user.getStatus().getCode())) {
			throw new InvalidCredentialsException();
		}

		List<CompanyMember> activeMemberships = companyMemberRepository.findAllByUserIdAndStatusCode(user.getId(), ACTIVE);
		if (activeMemberships.isEmpty()) {
			throw new InactiveMembershipException();
		}

		if (activeMemberships.size() == 1) {
			Company company = activeMemberships.getFirst().getCompany();
			IssuedToken issuedToken = tokenService.issueAccessToken(user, company, null, ipAddress, userAgent);
			return new LoginResponse(
				false,
				issuedToken.token(),
				issuedToken.expiresAt(),
				null,
				authMapper.toUserSummary(user),
				authMapper.toCompanySummary(company),
				null
			);
		}

		IssuedToken sessionToken = tokenService.issueSessionToken(user, ipAddress, userAgent);
		List<CompanySummaryResponse> companies = activeMemberships.stream()
			.map(CompanyMember::getCompany)
			.map(authMapper::toCompanySummary)
			.toList();

		return new LoginResponse(
			true,
			null,
			null,
			sessionToken.token(),
			authMapper.toUserSummary(user),
			null,
			companies
		);
	}

	@Transactional
	public AuthTokenResponse selectCompany(String sessionToken, UUID companyId, String ipAddress, String userAgent) {
		ValidatedToken validatedToken = tokenService.validateSessionToken(sessionToken);
		AuthenticatedUser authenticatedUser = validatedToken.authenticatedUser();

		CompanyMember membership = companyMemberRepository
			.findByUserIdAndCompanyIdAndStatusCode(authenticatedUser.userId(), companyId, ACTIVE)
			.orElseThrow(InvalidCompanyAccessException::new);

		IssuedToken accessToken = tokenService.issueAccessToken(
			membership.getUser(),
			membership.getCompany(),
			authenticatedUser.sessionId(),
			ipAddress,
			userAgent
		);

		return new AuthTokenResponse(
			accessToken.token(),
			accessToken.expiresAt(),
			authMapper.toUserSummary(membership.getUser()),
			authMapper.toCompanySummary(membership.getCompany())
		);
	}

	@Transactional
	public void logout(UUID tokenId) {
		tokenService.revokeToken(tokenId);
	}
}
