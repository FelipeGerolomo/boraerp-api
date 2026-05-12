# AGENTS.md

This file provides guidance to Codex (Codex.ai/code) when working with code in this repository.

## Status

Greenfield Spring Boot scaffold. Only `BoraerpApiApplication` exists so far — no domain code, controllers, entities, or Flyway migrations yet. Expect to create the package structure under `com.boraerp` as features are added.

## Commands

- Build: `./gradlew build`
- Run app: `./gradlew bootRun` (needs the infra in `docker-compose.yml` up — see below)
- All tests: `./gradlew test`
- Single test class: `./gradlew test --tests 'com.boraerp.BoraerpApiApplicationTests'`
- Single test method: `./gradlew test --tests 'com.boraerp.SomeTest.someMethod'`
- Native image: `./gradlew nativeCompile` → `build/native/nativeCompile/boraerp-api`; native tests: `./gradlew nativeTest` (requires GraalVM 25+)
- OCI image via buildpacks: `./gradlew bootBuildImage`

Local infra (Postgres, Redis, RabbitMQ, RedisInsight): `docker compose up -d`. `application.yaml` points at these on their default ports with user/pass `boraerp`.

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
