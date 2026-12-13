# FoodBridge

Food businesses offer surplus food; receivers request it; the donor approves
exactly one request. Core claim: concurrent approvals for one donation never
produce two approved requests.

## Prerequisites
- Java 21, Docker with Compose. (Node.js is needed from Day 8 for the UI.)

## Run (Day 1)
```bash
cp .env.example .env          # then set your own POSTGRES_PASSWORD
docker compose up -d
docker compose ps             # postgres should report "healthy"

cd backend
./mvnw spring-boot:run        # Windows PowerShell: .\mvnw.cmd spring-boot:run
curl http://localhost:8080/actuator/health   # {"status":"UP"}
```
Note: the Maven wrapper is generated on first setup (`mvn wrapper:wrapper`)
or by start.spring.io. Until then use `mvn spring-boot:run`.

Stop and keep data: `docker compose down`.
Stop and DELETE the database: `docker compose down -v`.

## Documentation
See `docs/`. Start with `docs/01-claim.md`.

## Status
Day 1: skeleton only. Not yet verified on a clean clone (see docs/decisions.md).
