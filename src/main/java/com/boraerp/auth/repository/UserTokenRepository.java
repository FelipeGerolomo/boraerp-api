package com.boraerp.auth.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.boraerp.auth.domain.UserToken;

public interface UserTokenRepository extends JpaRepository<UserToken, UUID> {

	Optional<UserToken> findByTokenHash(String tokenHash);

	List<UserToken> findAllByUserId(UUID userId);

	List<UserToken> findAllByUserIdAndRevokedAtIsNullAndExpiresAtAfter(UUID userId, Instant now);

	boolean existsBySessionIdAndRevokedAtIsNullAndExpiresAtAfter(UUID sessionId, Instant now);

	@Modifying
	@Query("""
		update UserToken t
		set t.revokedAt = :revokedAt
		where t.id = :tokenId and t.revokedAt is null
		""")
	int revokeToken(@Param("tokenId") UUID tokenId, @Param("revokedAt") Instant revokedAt);

	@Modifying
	@Query("""
		update UserToken t
		set t.revokedAt = :revokedAt
		where t.user.id = :userId and t.revokedAt is null
		""")
	int revokeAllUserTokens(@Param("userId") UUID userId, @Param("revokedAt") Instant revokedAt);

	@Modifying
	@Query("""
		update UserToken t
		set t.lastUsedAt = :lastUsedAt
		where t.id = :tokenId
		""")
	int updateLastUsedAt(@Param("tokenId") UUID tokenId, @Param("lastUsedAt") Instant lastUsedAt);

	@Modifying
	void deleteByExpiresAtBefore(Instant cutoff);
}
