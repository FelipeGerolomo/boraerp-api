package com.boraerp.membership.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.boraerp.membership.domain.CompanyMemberStatus;

public interface CompanyMemberStatusRepository extends JpaRepository<CompanyMemberStatus, Short> {

	Optional<CompanyMemberStatus> findByCode(String code);
}
