package com.boraerp.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.boraerp.auth.domain.UserToken;
import com.boraerp.auth.dto.AuthTokenResponse;
import com.boraerp.auth.dto.CompanySummaryResponse;
import com.boraerp.auth.dto.LoginRequest;
import com.boraerp.auth.dto.LoginResponse;
import com.boraerp.auth.dto.RegisterRequest;
import com.boraerp.auth.dto.RegisterResponse;
import com.boraerp.auth.dto.SelectCompanyRequest;
import com.boraerp.auth.dto.SwitchCompanyRequest;
import com.boraerp.auth.repository.UserTokenRepository;
import com.boraerp.auth.security.TokenHashService;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
class AuthFunctionalTest {

	private static final String AUTH_BASE = "/api/v1/auth";
	private static final String DEFAULT_PHONE = "+5544999999999";
	private static final String DEFAULT_PASSWORD = "StrongPassword123!";
	private static final ParameterizedTypeReference<Map<String, Object>> MAP_RESPONSE_TYPE =
		new ParameterizedTypeReference<>() {
		};

	@Autowired
	private TestRestTemplate restTemplate;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private UserStatusRepository userStatusRepository;

	@Autowired
	private CompanyRepository companyRepository;

	@Autowired
	private CompanyMemberRepository companyMemberRepository;

	@Autowired
	private CompanyStatusRepository companyStatusRepository;

	@Autowired
	private CompanyMemberRoleRepository companyMemberRoleRepository;

	@Autowired
	private CompanyMemberStatusRepository companyMemberStatusRepository;

	@Autowired
	private UserTokenRepository userTokenRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private TokenHashService tokenHashService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void cleanDatabase() {
		jdbcTemplate.execute("truncate table user_tokens, company_members, companies, users cascade");
	}

	@Test
	void shouldRegisterUserAndCompanySuccessfully() {
		RegisterRequest request = validRegisterRequest(uniqueEmail(), uniqueCnpj());

		ResponseEntity<RegisterResponse> response = restTemplate.postForEntity(
			AUTH_BASE + "/register",
			request,
			RegisterResponse.class
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		RegisterResponse body = requireBody(response);
		assertThat(body.userId()).isNotNull();
		assertThat(body.companyId()).isNotNull();

		User persistedUser = userRepository.findById(body.userId()).orElseThrow();
		Company persistedCompany = companyRepository.findById(body.companyId()).orElseThrow();
		CompanyMember persistedMembership = companyMemberRepository
			.findByCompanyIdAndUserId(body.companyId(), body.userId())
			.orElseThrow();

		String membershipRoleCode = jdbcTemplate.queryForObject("""
			select r.code
			from company_members cm
			join company_member_roles r on r.id = cm.role_id
			where cm.id = ?
			""", String.class, persistedMembership.getId());
		String membershipStatusCode = jdbcTemplate.queryForObject("""
			select s.code
			from company_members cm
			join company_member_statuses s on s.id = cm.status_id
			where cm.id = ?
			""", String.class, persistedMembership.getId());
		String userStatusCode = jdbcTemplate.queryForObject("""
			select s.code
			from users u
			join user_statuses s on s.id = u.status_id
			where u.id = ?
			""", String.class, persistedUser.getId());
		String companyStatusCode = jdbcTemplate.queryForObject("""
			select s.code
			from companies c
			join company_statuses s on s.id = c.status_id
			where c.id = ?
			""", String.class, persistedCompany.getId());

		assertThat(membershipRoleCode).isEqualTo("OWNER");
		assertThat(userStatusCode).isEqualTo("ACTIVE");
		assertThat(companyStatusCode).isEqualTo("ACTIVE");
		assertThat(membershipStatusCode).isEqualTo("ACTIVE");
		assertThat(persistedUser.getPasswordHash()).isNotEqualTo(request.password());
		assertThat(passwordEncoder.matches(request.password(), persistedUser.getPasswordHash())).isTrue();
	}

	@Test
	void shouldNotRegisterWithDuplicatedEmail() {
		String email = uniqueEmail();
		RegisterRequest first = validRegisterRequest(email, uniqueCnpj());
		RegisterRequest second = validRegisterRequest(email.toUpperCase(), uniqueCnpj());

		ResponseEntity<RegisterResponse> firstResponse = restTemplate.postForEntity(
			AUTH_BASE + "/register", first, RegisterResponse.class);
		assertThat(firstResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

		ResponseEntity<Map<String, Object>> secondResponse = postForMap(AUTH_BASE + "/register", second);
		assertThat(secondResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

		Integer count = jdbcTemplate.queryForObject(
			"select count(*) from users where lower(email) = lower(?)",
			Integer.class,
			email
		);
		assertThat(count).isEqualTo(1);
	}

	@Test
	void shouldNotRegisterWithDuplicatedCnpj() {
		String cnpj = uniqueCnpj();
		RegisterRequest first = validRegisterRequest(uniqueEmail(), cnpj);
		RegisterRequest second = validRegisterRequest(uniqueEmail(), cnpj);

		ResponseEntity<RegisterResponse> firstResponse = restTemplate.postForEntity(
			AUTH_BASE + "/register", first, RegisterResponse.class);
		assertThat(firstResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

		ResponseEntity<Map<String, Object>> secondResponse = postForMap(AUTH_BASE + "/register", second);
		assertThat(secondResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

		Integer count = jdbcTemplate.queryForObject(
			"select count(*) from companies where cnpj = ?",
			Integer.class,
			cnpj
		);
		assertThat(count).isEqualTo(1);
	}

	@Test
	void shouldNotRegisterWithInvalidData() {
		List<RegisterRequest> invalidRequests = new ArrayList<>();
		invalidRequests.add(new RegisterRequest("", "Last", DEFAULT_PHONE, "Company", uniqueCnpj(), uniqueEmail(), DEFAULT_PASSWORD));
		invalidRequests.add(new RegisterRequest("First", "", DEFAULT_PHONE, "Company", uniqueCnpj(), uniqueEmail(), DEFAULT_PASSWORD));
		invalidRequests.add(new RegisterRequest("First", "Last", DEFAULT_PHONE, "Company", uniqueCnpj(), "invalid-email", DEFAULT_PASSWORD));
		invalidRequests.add(new RegisterRequest("First", "Last", DEFAULT_PHONE, "Company", uniqueCnpj(), uniqueEmail(), "123"));
		invalidRequests.add(new RegisterRequest("First", "Last", DEFAULT_PHONE, "", uniqueCnpj(), uniqueEmail(), DEFAULT_PASSWORD));
		invalidRequests.add(new RegisterRequest("First", "Last", DEFAULT_PHONE, "Company", "", uniqueEmail(), DEFAULT_PASSWORD));
		invalidRequests.add(new RegisterRequest("First", "Last", DEFAULT_PHONE, "Company", "123", uniqueEmail(), DEFAULT_PASSWORD));

		for (RegisterRequest invalidRequest : invalidRequests) {
			ResponseEntity<Map<String, Object>> response = postForMap(AUTH_BASE + "/register", invalidRequest);
			assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
			Map<String, Object> problem = requireBody(response);
			assertThat(problem).containsKey("title");
		}
	}

	@Test
	void shouldLoginSingleCompanyUserAndPersistAccessToken() {
		String email = uniqueEmail();
		String cnpj = uniqueCnpj();
		registerUser(email, cnpj);

		ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		LoginResponse body = requireBody(response);
		assertThat(body.requiresCompanySelection()).isFalse();
		assertThat(body.accessToken()).isNotBlank();
		assertThat(body.expiresAt()).isNotNull();
		assertThat(body.user()).isNotNull();
		assertThat(body.company()).isNotNull();
		assertThat(body.sessionToken()).isNull();

		UserToken persistedToken = findTokenByRawJwt(body.accessToken());
		assertThat(persistedToken.getCompany()).isNotNull();
		assertThat(persistedToken.getRevokedAt()).isNull();
		assertThat(persistedToken.getTokenType()).isEqualTo("ACCESS");
		assertThat(persistedToken.getTokenHash()).isNotEqualTo(body.accessToken());
		assertThat(persistedToken.getTokenHash()).doesNotContain(".");
		assertThat(persistedToken.getTokenHash()).hasSize(64);
	}

	@Test
	void shouldNotLoginWithNonExistingEmail() {
		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/login",
			new LoginRequest(uniqueEmail(), DEFAULT_PASSWORD)
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldNotLoginWithWrongPassword() {
		String email = uniqueEmail();
		registerUser(email, uniqueCnpj());

		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/login",
			new LoginRequest(email, "WrongPassword!")
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldNotLoginWithInactiveUser() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		UserStatus inactiveStatus = userStatusRepository.findByCode("INACTIVE").orElseThrow();
		user.setStatus(inactiveStatus);
		userRepository.save(user);

		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD)
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldReturnSessionTokenWhenUserHasMultipleCompanies() {
		String email = uniqueEmail();
		registerUser(email, uniqueCnpj());
		User user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
		Company secondCompany = createAdditionalActiveCompanyMembership(user, uniqueCnpj());

		ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		LoginResponse body = requireBody(response);
		assertThat(body.requiresCompanySelection()).isTrue();
		assertThat(body.sessionToken()).isNotBlank();
		assertThat(body.accessToken()).isNull();
		assertThat(body.company()).isNull();
		assertThat(body.companies()).hasSize(2);
		assertThat(body.companies().stream().map(CompanySummaryResponse::id))
			.contains(secondCompany.getId());

		UserToken persistedToken = findTokenByRawJwt(body.sessionToken());
		assertThat(persistedToken.getCompany()).isNull();
		assertThat(persistedToken.getTokenType()).isEqualTo("SESSION");
		assertThat(persistedToken.getRevokedAt()).isNull();

		Duration ttl = Duration.between(persistedToken.getIssuedAt(), persistedToken.getExpiresAt());
		assertThat(ttl).isBetween(Duration.ofMinutes(9), Duration.ofMinutes(11));
	}

	@Test
	void shouldSelectValidCompanyAfterMultiCompanyLogin() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		Company secondCompany = createAdditionalActiveCompanyMembership(user, uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);

		ResponseEntity<AuthTokenResponse> response = restTemplate.postForEntity(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), secondCompany.getId()),
			AuthTokenResponse.class
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		AuthTokenResponse body = requireBody(response);
		assertThat(body.accessToken()).isNotBlank();
		assertThat(body.company().id()).isEqualTo(secondCompany.getId());

		UserToken persistedToken = findTokenByRawJwt(body.accessToken());
		assertThat(persistedToken.getCompany()).isNotNull();
		assertThat(persistedToken.getCompany().getId()).isEqualTo(secondCompany.getId());
		assertThat(persistedToken.getRevokedAt()).isNull();
		assertThat(persistedToken.getTokenType()).isEqualTo("ACCESS");
	}

	@Test
	void shouldNotSelectCompanyWithoutMembership() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		createAdditionalActiveCompanyMembership(user, uniqueCnpj());
		Company unrelatedCompany = createUnrelatedCompany(uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);

		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), unrelatedCompany.getId())
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	void shouldNotSelectCompanyWithInvalidSessionToken() {
		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest("invalid.token.value", UUID.randomUUID())
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldNotSelectCompanyWithRevokedSessionToken() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		Company secondCompany = createAdditionalActiveCompanyMembership(user, uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);

		UserToken sessionToken = findTokenByRawJwt(login.sessionToken());
		sessionToken.setRevokedAt(Instant.now());
		userTokenRepository.save(sessionToken);

		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), secondCompany.getId())
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldNotSelectCompanyWithExpiredSessionToken() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		Company secondCompany = createAdditionalActiveCompanyMembership(user, uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);

		UserToken sessionToken = findTokenByRawJwt(login.sessionToken());
		sessionToken.setExpiresAt(Instant.now().minusSeconds(5));
		userTokenRepository.save(sessionToken);

		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), secondCompany.getId())
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldSwitchCompanyAndIssueNewTokenWithoutRelogin() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		Company secondCompany = createAdditionalActiveCompanyMembership(user, uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);

		ResponseEntity<AuthTokenResponse> firstAccessResponse = restTemplate.postForEntity(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), registration.companyId()),
			AuthTokenResponse.class
		);
		AuthTokenResponse firstAccess = requireBody(firstAccessResponse);

		ResponseEntity<AuthTokenResponse> switchResponse = restTemplate.exchange(
			AUTH_BASE + "/switch-company",
			HttpMethod.POST,
			authorizedEntity(firstAccess.accessToken(), new SwitchCompanyRequest(secondCompany.getId())),
			AuthTokenResponse.class
		);

		assertThat(switchResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
		AuthTokenResponse switched = requireBody(switchResponse);
		assertThat(switched.accessToken()).isNotBlank();
		assertThat(switched.company().id()).isEqualTo(secondCompany.getId());

		UserToken switchedToken = findTokenByRawJwt(switched.accessToken());
		assertThat(switchedToken.getCompany().getId()).isEqualTo(secondCompany.getId());
		assertThat(switchedToken.getRevokedAt()).isNull();
		assertThat(switchedToken.getTokenType()).isEqualTo("ACCESS");

		ResponseEntity<AuthTokenResponse> switchBackResponse = restTemplate.exchange(
			AUTH_BASE + "/switch-company",
			HttpMethod.POST,
			authorizedEntity(switched.accessToken(), new SwitchCompanyRequest(registration.companyId())),
			AuthTokenResponse.class
		);
		assertThat(switchBackResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
	}

	@Test
	void shouldNotSwitchToCompanyWithoutMembership() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		createAdditionalActiveCompanyMembership(user, uniqueCnpj());
		Company unrelatedCompany = createUnrelatedCompany(uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);
		ResponseEntity<AuthTokenResponse> firstAccessResponse = restTemplate.postForEntity(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), registration.companyId()),
			AuthTokenResponse.class
		);
		AuthTokenResponse firstAccess = requireBody(firstAccessResponse);

		ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
			AUTH_BASE + "/switch-company",
			HttpMethod.POST,
			authorizedEntity(firstAccess.accessToken(), new SwitchCompanyRequest(unrelatedCompany.getId())),
			MAP_RESPONSE_TYPE
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	void shouldNotSwitchWithoutAuthorizationHeader() {
		ResponseEntity<Map<String, Object>> response = postForMap(
			AUTH_BASE + "/switch-company",
			new SwitchCompanyRequest(UUID.randomUUID())
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldNotSwitchWithInvalidToken() {
		ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
			AUTH_BASE + "/switch-company",
			HttpMethod.POST,
			authorizedEntity("invalid.token", new SwitchCompanyRequest(UUID.randomUUID())),
			MAP_RESPONSE_TYPE
		);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void shouldLogoutAndRejectFurtherRequestsWithRevokedToken() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);
		String accessToken = login.accessToken();
		assertThat(accessToken).isNotBlank();

		ResponseEntity<Map<String, Object>> logoutResponse = restTemplate.exchange(
			AUTH_BASE + "/logout",
			HttpMethod.POST,
			authorizedEntity(accessToken, null),
			MAP_RESPONSE_TYPE
		);
		assertThat(logoutResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

		UserToken token = findTokenByRawJwt(accessToken);
		assertThat(token.getRevokedAt()).isNotNull();

		ResponseEntity<Map<String, Object>> rejectedResponse = restTemplate.exchange(
			AUTH_BASE + "/switch-company",
			HttpMethod.POST,
			authorizedEntity(accessToken, new SwitchCompanyRequest(registration.companyId())),
			MAP_RESPONSE_TYPE
		);
		assertThat(rejectedResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void protectedEndpointShouldRequireValidTokenAndResolveContext() {
		String email = uniqueEmail();
		RegisterResponse registration = registerUser(email, uniqueCnpj());
		User user = userRepository.findById(registration.userId()).orElseThrow();
		Company secondCompany = createAdditionalActiveCompanyMembership(user, uniqueCnpj());

		ResponseEntity<Map<String, Object>> withoutToken = postForMap(
			AUTH_BASE + "/switch-company",
			new SwitchCompanyRequest(secondCompany.getId())
		);
		assertThat(withoutToken.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

		ResponseEntity<LoginResponse> loginResponse = restTemplate.postForEntity(
			AUTH_BASE + "/login",
			new LoginRequest(email, DEFAULT_PASSWORD),
			LoginResponse.class
		);
		LoginResponse login = requireBody(loginResponse);
		ResponseEntity<AuthTokenResponse> firstAccessResponse = restTemplate.postForEntity(
			AUTH_BASE + "/select-company",
			new SelectCompanyRequest(login.sessionToken(), registration.companyId()),
			AuthTokenResponse.class
		);
		AuthTokenResponse firstAccess = requireBody(firstAccessResponse);

		ResponseEntity<AuthTokenResponse> withValidToken = restTemplate.exchange(
			AUTH_BASE + "/switch-company",
			HttpMethod.POST,
			authorizedEntity(firstAccess.accessToken(), new SwitchCompanyRequest(secondCompany.getId())),
			AuthTokenResponse.class
		);
		assertThat(withValidToken.getStatusCode()).isEqualTo(HttpStatus.OK);
		AuthTokenResponse withValidTokenBody = requireBody(withValidToken);
		assertThat(withValidTokenBody.company().id()).isEqualTo(secondCompany.getId());
	}

	private RegisterRequest validRegisterRequest(String email, String cnpj) {
		String companyNameSuffix = cnpj.substring(cnpj.length() - 4);
		return new RegisterRequest(
			"First",
			"Last",
			DEFAULT_PHONE,
			"Company " + companyNameSuffix,
			cnpj,
			email,
			DEFAULT_PASSWORD
		);
	}

	private RegisterResponse registerUser(String email, String cnpj) {
		RegisterRequest request = new RegisterRequest(
			"First",
			"Last",
			DEFAULT_PHONE,
			"Company " + cnpj.substring(cnpj.length() - 4),
			cnpj,
			email,
			DEFAULT_PASSWORD
		);
		ResponseEntity<RegisterResponse> response = restTemplate.postForEntity(
			AUTH_BASE + "/register",
			request,
			RegisterResponse.class
		);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		return requireBody(response);
	}

	private ResponseEntity<Map<String, Object>> postForMap(String path, Object body) {
		return restTemplate.exchange(
			path,
			HttpMethod.POST,
			new HttpEntity<>(body),
			MAP_RESPONSE_TYPE
		);
	}

	private <T> T requireBody(ResponseEntity<T> response) {
		return Objects.requireNonNull(response.getBody(), "Response body must not be null");
	}

	private UserToken findTokenByRawJwt(String rawToken) {
		String hash = tokenHashService.hash(rawToken);
		return userTokenRepository.findByTokenHash(hash).orElseThrow();
	}

	private Company createAdditionalActiveCompanyMembership(User user, String cnpj) {
		CompanyStatus activeCompanyStatus = companyStatusRepository.findByCode("ACTIVE").orElseThrow();
		CompanyMemberRole memberRole = companyMemberRoleRepository.findByCode("MEMBER").orElseThrow();
		CompanyMemberStatus activeMemberStatus = companyMemberStatusRepository.findByCode("ACTIVE").orElseThrow();

		Company company = Company.builder()
			.legalName("Additional Company " + cnpj.substring(cnpj.length() - 4))
			.cnpj(cnpj)
			.status(activeCompanyStatus)
			.build();
		company = companyRepository.save(company);

		CompanyMember membership = CompanyMember.builder()
			.company(company)
			.user(user)
			.role(memberRole)
			.status(activeMemberStatus)
			.invitedByUser(user)
			.joinedAt(Instant.now())
			.build();
		companyMemberRepository.save(membership);

		return company;
	}

	private Company createUnrelatedCompany(String cnpj) {
		CompanyStatus activeCompanyStatus = companyStatusRepository.findByCode("ACTIVE").orElseThrow();
		Company company = Company.builder()
			.legalName("Unrelated Company " + cnpj.substring(cnpj.length() - 4))
			.cnpj(cnpj)
			.status(activeCompanyStatus)
			.build();
		return companyRepository.save(company);
	}

	private HttpEntity<?> authorizedEntity(String token, Object body) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setBearerAuth(token);
		return new HttpEntity<>(body, headers);
	}

	private String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@test.com";
	}

	private String uniqueCnpj() {
		long value = ThreadLocalRandom.current().nextLong(0, 100_000_000_000_000L);
		return String.format("%014d", value);
	}
}
