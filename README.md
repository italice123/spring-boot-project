# spring-boot-project

Spring Boot 3.5 (Java 21) starter — Web + Validation, JPA (SQL Server), Liquibase, OpenAPI/Swagger, Actuator, Lombok, Docker

## Getting started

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
docker compose --profile full up --build
```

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
