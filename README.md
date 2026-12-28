# API Watchdog

Monitor websites and APIs, see uptime and response time live, and (next stages) get alerts and share a public status page.

**Stack:** Java 21, Spring Boot 3, PostgreSQL, WebSockets (STOMP), React + TypeScript, Recharts, Docker.

## Structure

```
api-watchdog/
├── docker-compose.yml
├── backend/                     Spring Boot API + scheduler
│   └── src/main/java/com/watchdog/
│       ├── model/               Monitor, CheckResult (JPA entities)
│       ├── repo/                Spring Data repositories
│       ├── service/             CheckService, SchedulerService, UrlGuard (SSRF)
│       ├── web/                 REST controller and DTOs
│       └── config/              CORS and WebSocket setup
└── frontend/                    React dashboard (Vite)
    └── src/
        ├── api.ts               REST + live WebSocket hook
        └── components/          Sidebar, AddMonitorBar, KpiCards, MonitorTable, MonitorDetail
```

## Run it

1. Start the database: `docker compose up -d db`
2. Backend: `cd backend && mvn spring-boot:run` (runs on port 8080)
3. Frontend: `cd frontend && npm install && npm run dev` (open http://localhost:5173)

Add a URL such as `https://example.com` in the top bar and watch results appear.

## How a check works

1. `SchedulerService.tick()` runs every 5 seconds and finds monitors that are due.
2. Each due monitor is checked on a virtual thread, so slow sites never block others.
3. `CheckService` sends the request and measures the time. `UrlGuard` blocks private addresses.
4. The result is saved, the monitor goes DOWN after 3 failures in a row, and the result is pushed to the browser over WebSocket.

## Roadmap (build in this order)

- [x] Stage 1: monitor CRUD, scheduled checks, live dashboard
- [ ] Stage 2: tests (JUnit + a fake slow/broken server), Testcontainers
- [ ] Stage 3: login with Spring Security + JWT, monitors belong to a user
- [ ] Stage 4: incidents table, email and Telegram alerts (down and recovery)
- [ ] Stage 5: public status page (`/status/{slug}`), hourly roll-ups and old-data cleanup
- [ ] Stage 6: `FOR UPDATE SKIP LOCKED` for multiple instances, Flyway, deployment, failure-scenarios section here
