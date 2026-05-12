package com.boraerp.company.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.boraerp.company.domain.CompanyStatus;

public interface CompanyStatusRepository extends JpaRepository<CompanyStatus, Short> {

	Optional<CompanyStatus> findByCode(String code);
}
