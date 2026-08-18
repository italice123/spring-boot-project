# spring-boot-project

โครงเปล่า Spring Boot 3.5 (Java 21) — Web + Validation, JPA (SQL Server), Liquibase, OpenAPI/Swagger, Actuator, Lombok, Docker

## เริ่มใช้งาน

```bash
docker compose up -d mssql
```

รอ container healthy (`docker compose ps`) แล้วสตาร์ทแอป:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

| ปลายทาง | URL |
| --- | --- |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |

รันทั้ง stack ใน Docker:

```bash
docker compose --profile full up --build
```

## โครงสร้าง

```
src/main/java/com/example/springbootproject/
├── SpringBootProjectApplication.java
├── config/       # bean configuration (OpenApiConfig)
├── common/       # cross-cutting: exception handler, shared types
├── entity/       # JPA entities
├── repository/   # Spring Data repositories
├── service/      # business logic
├── dto/          # request/response records
└── controller/   # REST controllers

src/main/resources/
├── application.yml         # config หลัก (override ได้ด้วย env var)
├── application-local.yml   # profile `local`: verbose logging
└── db/changelog/           # Liquibase (ดู changes/README.md)
```

## Database

Hibernate ตั้ง `ddl-auto: validate` — schema เป็นของ Liquibase อย่างเดียว
เพิ่มตารางใหม่โดยสร้างไฟล์ใน `src/main/resources/db/changelog/changes/`
(`db.changelog-master.yaml` โหลดทั้งโฟลเดอร์เรียงตามชื่อไฟล์อัตโนมัติ)

ค่า connection override ผ่าน env var: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SERVER_PORT`

## Test

```bash
./mvnw test
```

เขียนเทสต์ได้ 2 ชั้น:

- `@WebMvcTest` — โหลดแค่ชั้น web, mock service ทิ้ง, ไม่ต้องใช้ Docker (เร็วระดับต่ำกว่าวินาที)
- integration test — สืบทอดจาก `AbstractIntegrationTest` ซึ่งสตาร์ท SQL Server ด้วย
  Testcontainers แล้วให้ Liquibase สร้าง schema เหมือน production — ต้องมี Docker รันอยู่

## Coverage

JaCoCo รันอัตโนมัติพร้อม `./mvnw test` รายงานอยู่ที่ `target/site/jacoco/index.html`

```bash
./mvnw test && open target/site/jacoco/index.html
```

`SpringBootProjectApplication` กับ package `config/` ถูก exclude ไว้เพราะไม่มี logic ให้เทสต์
