# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Status

Greenfield Spring Boot scaffold. Only `BoraerpApiApplication` exists so far — no domain code, controllers, entities, or Flyway migrations yet. Expect to create the package structure under `com.boraerp` as features are added.

## Architecture Standards

- Modular monolith.
- Domain-first package organization.
- Each module owns:
  - `domain`
  - `repository`
  - `dto`
  - `mapper`
  - `service`
  - `exception`
- Avoid global layer-based architecture.
- Controllers must remain thin.
- Business rules belong in services.
- DTOs should never expose JPA entities directly.
- Prefer `LAZY` relationships.
- Avoid bidirectional mappings unless necessary.
- Database schema is managed only by Flyway.
- PostgreSQL 18 UUIDv7 is the standard ID strategy.
- Lookup/reference tables are preferred over SQL enums.
- Use `ProblemDetail` for API errors.
- Avoid over-engineering and premature abstractions.

### Initial Modules

- `auth`
- `user`
- `company`
- `membership`

## Authentication Architecture

- JWT-based, stateless authentication for API requests.
- JWT validation is database-backed through `user_tokens`; JWT signature alone is not enough.
- Tokens are always persisted as metadata rows and are revocable.
- Raw JWT values are never stored in the database; only `SHA-256` token hashes are persisted.
- Authentication supports two token types:
  - `SESSION`: short-lived token used when a user has multiple companies and must select one.
  - `ACCESS`: company-scoped token used for authenticated API access.
- Company context is embedded in access tokens (`companyId`) and is required for secured business endpoints.
- Company switching is supported without re-login while the current authenticated session is still valid.
- In-memory session/token stores are intentionally avoided to support revocation, auditability, and horizontal scaling.

### Auth Endpoints

- `POST /api/v1/auth/register`: creates user, company, and owner membership.
- `POST /api/v1/auth/login`: returns direct access token (single company) or session token + company list (multi-company).
- `POST /api/v1/auth/select-company`: exchanges a valid session token for a company-scoped access token.
- `POST /api/v1/auth/switch-company`: authenticated company context switch that issues a new access token.
- `POST /api/v1/auth/logout`: revokes the currently authenticated token.

### Security Conventions

- Spring Security is configured as stateless (`SessionCreationPolicy.STATELESS`).
- Public routes are explicit (register/login/select-company, docs, and health), all others require authentication.
- JWT claims include `userId`, `companyId` (nullable for session tokens), `sessionId`, `tokenId`, `tokenType`, `iat`, and `exp`.
- Current authenticated identity and company context are resolved via `AuthenticatedUser` and `CurrentCompanyContext`.
- API errors are returned as RFC-style `ProblemDetail` payloads.

## Authentication Functional Test Standards

- Authentication tests must run real HTTP API flows with `@SpringBootTest(webEnvironment = RANDOM_PORT)`.
- Do not mock core authentication services (`RegistrationService`, `AuthenticationService`, `TokenService`, filters, repositories).
- Validate both HTTP responses and persisted database state (`users`, `companies`, `company_members`, `user_tokens`).
- Use unique test data per test (email/CNPJ) to avoid coupling and order dependencies.
- Tests must not depend on execution order and should remain isolated.

## Test Environment Patterns

- All automated tests must run against the dedicated PostgreSQL database `boraerp_test`.
- Tests must never use the default/local development database `boraerp`.
- Test datasource defaults are defined in `src/test/resources/application.yaml`.
- Profile-specific test overrides can be defined in `src/test/resources/application-<profile>.yaml` (for example `application-test.yaml`).
- Functional tests may use `@ActiveProfiles("test")`, but the global test datasource must still point to `boraerp_test`.
- Any test that mutates domain data must clean up only mutable business tables and must not remove lookup/reference seed data created by Flyway migrations.

## Commands

- Build: `./gradlew build`
- Run app: `./gradlew bootRun` (needs the infra in `docker-compose.yml` up — see below)
- All tests: `./gradlew test`
- Single test class: `./gradlew test --tests 'com.boraerp.BoraerpApiApplicationTests'`
- Single test method: `./gradlew test --tests 'com.boraerp.SomeTest.someMethod'`
- Native image: `./gradlew nativeCompile` → `build/native/nativeCompile/boraerp-api`; native tests: `./gradlew nativeTest` (requires GraalVM 25+)
- OCI image via buildpacks: `./gradlew bootBuildImage`

Local infra (Postgres, Redis, RabbitMQ, RedisInsight): `docker compose up -d`. `application.yaml` points at these on their default ports with user/pass `boraerp`.
Test DB bootstrap (first time only): create `boraerp_test` in local Postgres before running tests.

## Toolchain

- Java 25 (Gradle toolchain pins this — the JDK running Gradle only matters for native compilation).
- Spring Boot 4.0.x. Uses `spring-boot-starter-web` (servlet MVC stack) plus the Boot 4 starter names `spring-boot-starter-restclient`, `spring-boot-starter-flyway`, `spring-boot-starter-security-oauth2-resource-server`, and `*-test` variants of each starter for test scope.
- Hibernate 7.2 with bytecode enhancement: `enableAssociationManagement = true` is on, so setting one side of a bidirectional association auto-maintains the other.

## Architecture notes

- Persistence: Spring Data JPA on Postgres, schema owned by Flyway (`classpath:db/migration`, `V<n>__desc.sql`). `spring.jpa.hibernate.ddl-auto` is `validate` — Hibernate never mutates the schema; every change goes through a migration. `open-in-view` is disabled, so lazy associations must be initialized inside the transactional/service layer, not in controllers or serialization.
- Caching / shared state: Redis via Lettuce. RedisInsight is exposed on `:5540` for inspection.
- Messaging: RabbitMQ via `spring-boot-starter-amqp`; listener retry is enabled in `application.yaml`. Management UI on `:15672`.
- Web: Spring MVC (servlet stack) + `springdoc-openapi` — Swagger UI at `/swagger-ui.html`, spec at `/v3/api-docs`. Outbound HTTP should use `RestClient` (the `restclient` starter), not `RestTemplate`/`WebClient`.
- Security: `spring-boot-starter-security` + OAuth2 resource server are on the classpath but **not configured** — there is no `SecurityFilterChain` bean and no `spring.security.oauth2.resourceserver.*` properties, so JWT validation is inert until both are added. Adding the issuer/JWK config without a filter chain (or vice versa) is the usual footgun here.
- Observability: Actuator exposes `health,info,metrics,prometheus`; Micrometer ships a Prometheus registry at `/actuator/prometheus`. Health probes (`liveness`/`readiness`) are enabled.

## Config caveats

- `application.yaml` carries plaintext local-dev credentials. Anything beyond local must move to env vars / externalized config.
- App startup fails if Postgres isn't reachable (JPA + Flyway both need it at boot).
