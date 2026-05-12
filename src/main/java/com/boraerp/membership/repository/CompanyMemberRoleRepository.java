package com.boraerp.membership.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.boraerp.membership.domain.CompanyMemberRole;

public interface CompanyMemberRoleRepository extends JpaRepository<CompanyMemberRole, Short> {

	Optional<CompanyMemberRole> findByCode(String code);
}
