package com.boraerp.auth.security;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import com.boraerp.auth.domain.TokenType;

@Service
public class JwtService {

	private final JwtEncoder jwtEncoder;
	private final JwtDecoder jwtDecoder;
	private final AuthProperties authProperties;

	public JwtService(JwtEncoder jwtEncoder, JwtDecoder jwtDecoder, AuthProperties authProperties) {
		this.jwtEncoder = jwtEncoder;
		this.jwtDecoder = jwtDecoder;
		this.authProperties = authProperties;
	}

	public String generateToken(UUID userId, String email, UUID companyId, UUID sessionId, UUID tokenId, TokenType tokenType,
			Instant issuedAt, Instant expiresAt) {
		JwtClaimsSet.Builder claimsBuilder = JwtClaimsSet.builder()
			.issuer(authProperties.getIssuer())
			.subject(userId.toString())
			.id(tokenId.toString())
			.issuedAt(issuedAt)
			.expiresAt(expiresAt)
			.claim("uid", userId.toString())
			.claim("sid", sessionId.toString())
			.claim("tt", tokenType.name())
			.claim("email", email);
		if (companyId != null) {
			claimsBuilder.claim("cid", companyId.toString());
		}

		JwsHeader jwsHeader = JwsHeader.with(MacAlgorithm.HS256).build();
		JwtEncoderParameters parameters = JwtEncoderParameters.from(jwsHeader, claimsBuilder.build());
		return jwtEncoder.encode(parameters).getTokenValue();
	}

	public Jwt decodeToken(String token) {
		return jwtDecoder.decode(token);
	}
}
