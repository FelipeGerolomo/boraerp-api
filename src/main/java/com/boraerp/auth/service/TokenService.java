package com.boraerp.auth.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.boraerp.auth.domain.TokenType;
import com.boraerp.auth.domain.UserToken;
import com.boraerp.auth.exception.InvalidTokenException;
import com.boraerp.auth.exception.TokenExpiredException;
import com.boraerp.auth.exception.TokenRevokedException;
import com.boraerp.auth.repository.UserTokenRepository;
import com.boraerp.auth.security.AuthProperties;
import com.boraerp.auth.security.AuthenticatedUser;
import com.boraerp.auth.security.JwtService;
import com.boraerp.auth.security.TokenHashService;
import com.boraerp.company.domain.Company;
import com.boraerp.user.domain.User;

@Service
public class TokenService {

	private static final String TOKEN_TYPE_CLAIM = "tt";

	private final UserTokenRepository userTokenRepository;
	private final JwtService jwtService;
	private final TokenHashService tokenHashService;
	private final AuthProperties authProperties;

	public TokenService(UserTokenRepository userTokenRepository, JwtService jwtService,
			TokenHashService tokenHashService, AuthProperties authProperties) {
		this.userTokenRepository = userTokenRepository;
		this.jwtService = jwtService;
		this.tokenHashService = tokenHashService;
		this.authProperties = authProperties;
	}

	@Transactional
	public IssuedToken issueSessionToken(User user, String ipAddress, String userAgent) {
		return issueToken(user, null, UUID.randomUUID(), TokenType.SESSION, authProperties.getSessionTokenTtl(), ipAddress,
			userAgent);
	}

	@Transactional
	public IssuedToken issueAccessToken(User user, Company company, UUID sessionId, String ipAddress, String userAgent) {
		UUID effectiveSessionId = sessionId != null ? sessionId : UUID.randomUUID();
		return issueToken(user, company, effectiveSessionId, TokenType.ACCESS, authProperties.getAccessTokenTtl(),
			ipAddress, userAgent);
	}

	@Transactional
	public void revokeToken(UUID tokenId) {
		userTokenRepository.revokeToken(tokenId, Instant.now());
	}

	@Transactional
	public ValidatedToken validateSessionToken(String rawToken) {
		return validate(rawToken, TokenType.SESSION);
	}

	@Transactional
	public ValidatedToken validateAccessToken(String rawToken) {
		return validate(rawToken, TokenType.ACCESS);
	}

	private IssuedToken issueToken(User user, Company company, UUID sessionId, TokenType tokenType,
			java.time.Duration ttl, String ipAddress, String userAgent) {
		Instant issuedAt = Instant.now();
		Instant expiresAt = issuedAt.plus(ttl);

		UserToken tokenEntity = UserToken.builder()
			.user(user)
			.company(company)
			.tokenHash("PENDING-" + UUID.randomUUID())
			.tokenType(tokenType.name())
			.sessionId(sessionId)
			.issuedAt(issuedAt)
			.expiresAt(expiresAt)
			.ipAddress(ipAddress)
			.userAgent(userAgent)
			.build();

		UserToken persisted = userTokenRepository.saveAndFlush(tokenEntity);

		String rawToken = jwtService.generateToken(user.getId(), user.getEmail(), company != null ? company.getId() : null,
			sessionId, persisted.getId(), tokenType, issuedAt, expiresAt);

		persisted.setTokenHash(tokenHashService.hash(rawToken));
		userTokenRepository.save(persisted);

		return new IssuedToken(rawToken, expiresAt, sessionId, persisted.getId(), tokenType);
	}

	private ValidatedToken validate(String rawToken, TokenType expectedType) {
		Jwt jwt;
		try {
			jwt = jwtService.decodeToken(rawToken);
		}
		catch (JwtException ex) {
			String message = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
			if (message.contains("expired")) {
				throw new TokenExpiredException();
			}
			throw new InvalidTokenException("Token signature or claims are invalid");
		}

		String tokenHash = tokenHashService.hash(rawToken);
		UserToken tokenEntity = userTokenRepository.findByTokenHash(tokenHash)
			.orElseThrow(() -> new InvalidTokenException("Token was not found"));

		if (tokenEntity.isRevoked()) {
			throw new TokenRevokedException();
		}
		if (tokenEntity.isExpired(Instant.now())) {
			throw new TokenExpiredException();
		}

		AuthenticatedUser authenticatedUser = toAuthenticatedUser(jwt);

		if (authenticatedUser.tokenType() != expectedType) {
			throw new InvalidTokenException("Token type is not valid for this operation");
		}
		if (!tokenEntity.getId().equals(authenticatedUser.tokenId())) {
			throw new InvalidTokenException("Token ID mismatch");
		}
		if (!tokenEntity.getUser().getId().equals(authenticatedUser.userId())) {
			throw new InvalidTokenException("Token user mismatch");
		}
		if (!tokenEntity.getSessionId().equals(authenticatedUser.sessionId())) {
			throw new InvalidTokenException("Token session mismatch");
		}
		boolean activeSession = userTokenRepository.existsBySessionIdAndRevokedAtIsNullAndExpiresAtAfter(
			authenticatedUser.sessionId(), Instant.now());
		if (!activeSession) {
			throw new InvalidTokenException("Session is no longer active");
		}

		if (expectedType == TokenType.ACCESS) {
			if (authenticatedUser.companyId() == null || tokenEntity.getCompany() == null) {
				throw new InvalidTokenException("Company-scoped token is required");
			}
			if (!tokenEntity.getCompany().getId().equals(authenticatedUser.companyId())) {
				throw new InvalidTokenException("Token company mismatch");
			}
		}

		userTokenRepository.updateLastUsedAt(tokenEntity.getId(), Instant.now());
		return new ValidatedToken(tokenEntity, authenticatedUser);
	}

	private AuthenticatedUser toAuthenticatedUser(Jwt jwt) {
		UUID userId = parseUuid(jwt.getClaimAsString("uid"), "uid");
		UUID sessionId = parseUuid(jwt.getClaimAsString("sid"), "sid");
		UUID tokenId = parseUuid(jwt.getClaimAsString("jti"), "jti");
		String tokenTypeValue = jwt.getClaimAsString(TOKEN_TYPE_CLAIM);
		TokenType tokenType = parseTokenType(tokenTypeValue);
		String companyClaim = jwt.getClaimAsString("cid");
		UUID companyId = companyClaim != null ? parseUuid(companyClaim, "cid") : null;
		String email = jwt.getClaimAsString("email");

		return new AuthenticatedUser(userId, companyId, sessionId, tokenId, email, tokenType);
	}

	private UUID parseUuid(String value, String claimName) {
		try {
			return UUID.fromString(value);
		}
		catch (Exception ex) {
			throw new InvalidTokenException("Invalid claim format: " + claimName);
		}
	}

	private TokenType parseTokenType(String value) {
		try {
			return TokenType.valueOf(value);
		}
		catch (Exception ex) {
			throw new InvalidTokenException("Invalid token type claim");
		}
	}

	public record IssuedToken(String token, Instant expiresAt, UUID sessionId, UUID tokenId, TokenType tokenType) {
	}

	public record ValidatedToken(UserToken userToken, AuthenticatedUser authenticatedUser) {
	}
}
