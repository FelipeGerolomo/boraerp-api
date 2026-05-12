package com.boraerp.auth.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.boraerp.auth.dto.AuthTokenResponse;
import com.boraerp.auth.exception.InvalidCompanyAccessException;
import com.boraerp.auth.mapper.AuthMapper;
import com.boraerp.auth.security.AuthenticatedUser;
import com.boraerp.auth.service.TokenService.IssuedToken;
import com.boraerp.membership.domain.CompanyMember;
import com.boraerp.membership.repository.CompanyMemberRepository;

@Service
public class CompanySwitchService {

	private static final String ACTIVE = "ACTIVE";

	private final CompanyMemberRepository companyMemberRepository;
	private final TokenService tokenService;
	private final AuthMapper authMapper;

	public CompanySwitchService(CompanyMemberRepository companyMemberRepository, TokenService tokenService,
			AuthMapper authMapper) {
		this.companyMemberRepository = companyMemberRepository;
		this.tokenService = tokenService;
		this.authMapper = authMapper;
	}

	@Transactional
	public AuthTokenResponse switchCompany(AuthenticatedUser authenticatedUser, UUID targetCompanyId, String ipAddress,
			String userAgent) {
		CompanyMember membership = companyMemberRepository
			.findByUserIdAndCompanyIdAndStatusCode(authenticatedUser.userId(), targetCompanyId, ACTIVE)
			.orElseThrow(InvalidCompanyAccessException::new);

		IssuedToken issuedToken = tokenService.issueAccessToken(
			membership.getUser(),
			membership.getCompany(),
			authenticatedUser.sessionId(),
			ipAddress,
			userAgent
		);

		tokenService.revokeToken(authenticatedUser.tokenId());

		return new AuthTokenResponse(
			issuedToken.token(),
			issuedToken.expiresAt(),
			authMapper.toUserSummary(membership.getUser()),
			authMapper.toCompanySummary(membership.getCompany())
		);
	}
}
