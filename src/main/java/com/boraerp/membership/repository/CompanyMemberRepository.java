package com.boraerp.membership.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.boraerp.membership.domain.CompanyMember;

public interface CompanyMemberRepository extends JpaRepository<CompanyMember, UUID> {

	boolean existsByCompanyIdAndUserId(UUID companyId, UUID userId);

	Optional<CompanyMember> findByCompanyIdAndUserId(UUID companyId, UUID userId);

	List<CompanyMember> findAllByUserId(UUID userId);

	List<CompanyMember> findAllByUserIdAndStatusCode(UUID userId, String statusCode);

	Optional<CompanyMember> findByUserIdAndCompanyIdAndStatusCode(UUID userId, UUID companyId, String statusCode);
}
