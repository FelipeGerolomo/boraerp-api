package com.boraerp.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.boraerp.auth.dto.RegisterRequest;
import com.boraerp.auth.dto.RegisterResponse;
import com.boraerp.auth.exception.ResourceConflictException;
import com.boraerp.company.domain.Company;
import com.boraerp.company.domain.CompanyStatus;
import com.boraerp.company.repository.CompanyRepository;
import com.boraerp.company.repository.CompanyStatusRepository;
import com.boraerp.membership.domain.CompanyMember;
import com.boraerp.membership.domain.CompanyMemberRole;
import com.boraerp.membership.domain.CompanyMemberStatus;
import com.boraerp.membership.repository.CompanyMemberRepository;
import com.boraerp.membership.repository.CompanyMemberRoleRepository;
import com.boraerp.membership.repository.CompanyMemberStatusRepository;
import com.boraerp.user.domain.User;
import com.boraerp.user.domain.UserStatus;
import com.boraerp.user.repository.UserRepository;
import com.boraerp.user.repository.UserStatusRepository;

@Service
public class RegistrationService {

	private static final String ACTIVE = "ACTIVE";
	private static final String OWNER = "OWNER";

	private final UserRepository userRepository;
	private final UserStatusRepository userStatusRepository;
	private final CompanyRepository companyRepository;
	private final CompanyStatusRepository companyStatusRepository;
	private final CompanyMemberRepository companyMemberRepository;
	private final CompanyMemberRoleRepository companyMemberRoleRepository;
	private final CompanyMemberStatusRepository companyMemberStatusRepository;
	private final PasswordEncoder passwordEncoder;

	public RegistrationService(UserRepository userRepository, UserStatusRepository userStatusRepository,
			CompanyRepository companyRepository, CompanyStatusRepository companyStatusRepository,
			CompanyMemberRepository companyMemberRepository, CompanyMemberRoleRepository companyMemberRoleRepository,
			CompanyMemberStatusRepository companyMemberStatusRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.userStatusRepository = userStatusRepository;
		this.companyRepository = companyRepository;
		this.companyStatusRepository = companyStatusRepository;
		this.companyMemberRepository = companyMemberRepository;
		this.companyMemberRoleRepository = companyMemberRoleRepository;
		this.companyMemberStatusRepository = companyMemberStatusRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public RegisterResponse register(RegisterRequest request) {
		if (userRepository.existsByEmailIgnoreCase(request.email())) {
			throw new ResourceConflictException("Email is already in use");
		}
		if (companyRepository.existsByCnpj(request.cnpj())) {
			throw new ResourceConflictException("CNPJ is already in use");
		}

		UserStatus activeUserStatus = userStatusRepository.findByCode(ACTIVE)
			.orElseThrow(() -> new IllegalStateException("Missing lookup data: user status ACTIVE"));
		CompanyStatus activeCompanyStatus = companyStatusRepository.findByCode(ACTIVE)
			.orElseThrow(() -> new IllegalStateException("Missing lookup data: company status ACTIVE"));
		CompanyMemberRole ownerRole = companyMemberRoleRepository.findByCode(OWNER)
			.orElseThrow(() -> new IllegalStateException("Missing lookup data: company member role OWNER"));
		CompanyMemberStatus activeMembershipStatus = companyMemberStatusRepository.findByCode(ACTIVE)
			.orElseThrow(() -> new IllegalStateException("Missing lookup data: company member status ACTIVE"));

		User user = User.builder()
			.firstName(request.firstName())
			.lastName(request.lastName())
			.email(request.email())
			.phone(request.phone())
			.passwordHash(passwordEncoder.encode(request.password()))
			.status(activeUserStatus)
			.build();
		user = userRepository.save(user);

		Company company = Company.builder()
			.legalName(request.companyName())
			.cnpj(request.cnpj())
			.status(activeCompanyStatus)
			.build();
		company = companyRepository.save(company);

		CompanyMember membership = CompanyMember.builder()
			.company(company)
			.user(user)
			.role(ownerRole)
			.status(activeMembershipStatus)
			.invitedByUser(user)
			.joinedAt(java.time.Instant.now())
			.build();
		companyMemberRepository.save(membership);

		return new RegisterResponse(user.getId(), company.getId(), "Registration completed successfully");
	}
}
