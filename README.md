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

## Frontend

Node.js 22.12 or newer. The dev server is http://localhost:5173 and proxies `/api` to the backend on port 8080, so the session cookie and the CSRF cookie stay on one origin. UI components are added with `npx shadcn@latest add <name>` from `frontend/`.

```bash
cd frontend
npm ci
npm run dev
```

```bash
npm run typecheck
npm run lint
npm run build
```
