# spring-boot-project

Spring Boot 3.5 (Java 21) starter — Web + Validation, JPA (SQL Server), Liquibase, OpenAPI/Swagger, Actuator, Lombok, Docker

## Getting started

Copy the environment file first — `.env` is git-ignored, and compose refuses to start
without it rather than falling back to a password that is public in this repository:

```bash
cp .env.example .env
```

```bash
docker compose up -d mssql
```

Wait for the container to report healthy (`docker compose ps`), then start the app:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

| Endpoint | URL |
| --- | --- |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |

Run the whole stack in Docker — this one also brings up Kafka and Redis, which the
app service waits on:

```bash
docker compose --profile full up -d --build
```

Every service reports a health status, the app included, so `docker compose ps` tells
you whether it is merely running or actually serving. All four restart on their own
unless they were stopped on purpose.

The app image is built by the multi-stage `Dockerfile`: a JDK compiles it, a JRE runs
it as a non-root user. Dependencies are resolved in their own layer, so editing `src/`
rebuilds in seconds.

Deployments pass `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (and optionally `REDIS_HOST`,
`REDIS_PORT`, `SERVER_PORT`) as environment variables. `application.yml` deliberately
has no fallback for the credentials, so a missing one stops the app at startup instead
of trying a known password. The throwaway values for the local containers live in the
`local` profile.

## Layout

```
src/main/java/com/example/springbootproject/
├── SpringBootProjectApplication.java
├── config/       # bean configuration (OpenApiConfig, ModelMapperConfig)
├── common/       # cross-cutting: exception handler, shared types
├── entity/       # JPA entities
├── repository/   # Spring Data repositories
├── service/      # business logic
├── dto/          # request and response payloads
└── controller/   # REST controllers

src/main/resources/
├── application.yml         # main config (env vars override it)
├── application-local.yml   # profile `local`: verbose logging
└── db/changelog/           # Liquibase
```

Requests and responses are separate types: `UserRequest` has no id, so a body can
never contradict the path it was sent to, while `UserResponse` is the only place an
id is exposed.

## Database

Hibernate runs with `ddl-auto: validate` — the schema belongs to Liquibase alone.

Every changeset lives in `db.changelog-master.yaml`. Append new ones at the end and
keep the ids in order; never edit a changeset that has already been applied, because
Liquibase compares checksums and fails at startup.

Connection settings are overridden through env vars: `DB_URL`, `DB_USERNAME`,
`DB_PASSWORD`, `SERVER_PORT`.

## Rate limit

`POST` and `PUT` are capped at 100 requests per 60 seconds per caller; reads are not
limited. The quota is counted against the `X-API-Key` header, falling back to the caller
address when no key is sent, and the buckets live in Redis so every instance of the app
shares one budget.

Callers that run out wait the whole minute and then get the full quota back at once,
rather than a token trickling in every 600ms.

| Header | On |
| --- | --- |
| `X-RateLimit-Limit` | every counted request |
| `X-RateLimit-Remaining` | every counted request |
| `Retry-After` | 429 responses, in seconds |

Rejections answer `429` with a `application/problem+json` body. If Redis is unreachable
the filter gives up after `app.rate-limit.redis-timeout` and lets the request through —
our infrastructure being down is not the caller's problem.

Everything is configured under `app.rate-limit` in `application.yml`; setting
`RATE_LIMIT_ENABLED=false` removes the filter and the Redis client entirely, which is how
the app runs on a machine with no Redis.

## Test

```bash
./mvnw test
```

Three layers are available:

- unit tests — plain Mockito, no Spring context, collaborators mocked. `UserServiceTests`
  is the example: one `@Nested` class per service method, BDD style (given / when / then),
  and the whole class runs in well under a second
- `@WebMvcTest` — loads the web layer only and mocks the service away, so no Docker needed
- integration tests — extend `AbstractIntegrationTest`, which starts SQL Server through
  Testcontainers and lets Liquibase build the schema exactly as in production. The
  container is static and shared across subclasses, so it starts once. Docker must be running

## Coverage

JaCoCo runs automatically with `./mvnw test`; the report lands in `target/site/jacoco/index.html`.

```bash
./mvnw test && open target/site/jacoco/index.html
```

`SpringBootProjectApplication` and the `config/` package are excluded — neither holds
logic worth covering.
