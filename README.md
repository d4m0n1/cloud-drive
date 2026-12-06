# cloud-drive

Multi-user cloud file storage, similar to Yandex Disk: Java/Spring Boot, React, Yandex Cloud.

The project is under development.

Specification: [docs/spec](docs/spec).

## Run

```bash
cp .env.example .env
docker compose --env-file .env -f infra/docker-compose.yml up -d --build
```

Site: http://localhost:8080. Mailpit: http://localhost:8025.

Nginx serves the frontend and proxies `/api` to the backend, so the session cookie and the CSRF cookie stay on one origin. PostgreSQL and Mailpit SMTP stay on the Docker network. The browser uploads and downloads files at http://localhost:8333.

After a code change, run the same command again so the images rebuild.

## Development

Node.js 22.12 or newer. UI components are added with `npx shadcn@latest add <name>` from `frontend/`.

Hot reload runs the backend and the Vite dev server on the host. Vite is http://localhost:5173 and proxies `/api` to port 8080. Stop the compose `backend` and `nginx` services first, so port 8080 is free. The local profile expects Postgres on `localhost:5432` and Mailpit SMTP on `localhost:1025`. This compose file does not publish those ports; add them on the `postgres` and `mailpit` services. SeaweedFS is already published on port 8333.

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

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
