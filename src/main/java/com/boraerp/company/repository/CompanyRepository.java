package com.boraerp.company.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.boraerp.company.domain.Company;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

	boolean existsByCnpj(String cnpj);

	Optional<Company> findByCnpj(String cnpj);
}
