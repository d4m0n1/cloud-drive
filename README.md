# cloud-drive

Multi-user cloud file storage, similar to Yandex Disk: Java/Spring Boot, React, Yandex Cloud.

The project is under development.

Specification: [docs/spec](docs/spec).

## Local dependencies

```bash
cp .env.example .env
docker compose -f infra/docker-compose.yml up -d
```

Services: PostgreSQL (`localhost:5432`), SeaweedFS S3 (`localhost:8333`), Mailpit SMTP (`1025`) and UI (`8025`).

Backend local profile:

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```
