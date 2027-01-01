# SmartWorkforce

Staff scheduling for a company with several venues. A pet project, developed as an
independent version of [ZackAndrew/SmartWorkforce](https://github.com/ZackAndrew/SmartWorkforce).

**Works now:** the venue API (create, read, update, delete) and the venue form component.
**Planned:** venue pages, employees, weekly schedule, sign-in with roles.

> There is no authentication yet. Do not expose the application to the internet.

## Stack

- Backend: Java 21, Spring Boot 4, PostgreSQL 17, Flyway
- Frontend: React 19, TypeScript, Vite, MUI, TanStack Query

## Run locally

You need JDK 21, Node.js 22 and Docker.

```sh
docker compose up -d db      # PostgreSQL on port 5434
./mvnw spring-boot:run       # API on http://localhost:8082
```

On Windows use `.\mvnw.cmd` instead of `./mvnw`.

In a second terminal:

```sh
cd frontend
npm ci
npm run dev                  # http://localhost:5173
```

API documentation: http://localhost:8082/swagger-ui.html

To run the backend without a JDK, use `docker compose up -d --build`.

## Checks

```sh
./mvnw verify                # needs Docker, starts its own database

cd frontend
npm run lint
npm test
npm run build
```

GitHub Actions runs the same checks on every pull request.

## API types

`frontend/src/api/schema.d.ts` is generated. After changing the API, start the backend and run:

```sh
cd frontend
npm run api:generate
```
