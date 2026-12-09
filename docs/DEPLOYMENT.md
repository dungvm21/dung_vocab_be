# Production Deployment Guide

This guide walks through publishing the quizlet-fake web application on a VPS with your own domain, end to end:

- **Backend** — Spring Boot API (`quizlet-fake`), Dockerized, exposed at `https://api.newworldday.com`
- **Frontend** — Angular app, built to static files, served by nginx at `https://newworldday.com`
- **Database** — PostgreSQL 15, Dockerized, never exposed publicly
- **TLS** — free Let's Encrypt certificates via certbot, auto-renewed

Target audience: one developer deploying for the first time. Every command is copy-pasteable.

---

## Table of contents

1. [Architecture](#1-architecture)
2. [Prerequisites](#2-prerequisites)
3. [DNS setup](#3-dns-setup)
4. [Required code changes before deploy](#4-required-code-changes-before-deploy)
5. [Backend: Dockerfile + production compose](#5-backend-dockerfile--production-compose)
6. [Frontend: production build](#6-frontend-production-build)
7. [VPS: server preparation](#7-vps-server-preparation)
8. [VPS: nginx + TLS](#8-vps-nginx--tls)
9. [Secrets and environment variables](#9-secrets-and-environment-variables)
10. [Deploy procedure](#10-deploy-procedure)
11. [Verify: smoke test checklist](#11-verify-smoke-test-checklist)
12. [Updating the app later](#12-updating-the-app-later)
13. [Operations: backups, logs, troubleshooting](#13-operations-backups-logs-troubleshooting)

---

## 1. Architecture

```
                    ┌────────────────────────── VPS (Ubuntu 22.04/24.04) ──────────────────────────┐
                    │                                                                              │
Browser ── HTTPS ──▶│  nginx (:80/:443)                                                            │
                    │   ├── newworldday.com        → /var/www/quizlet-fake/frontend  (Angular static)│
                    │   └── api.newworldday.com    → http://127.0.0.1:8081           (Spring Boot)   │
                    │                                                                              │
                    │  Docker network "quizlet-prod":                                              │
                    │   ├── quizlet-api        (Spring Boot 3.3.4, Java 17, port 8081 → host only) │
                    │   └── quizlet-postgres   (postgres:15-alpine, NO public port)                │
                    └──────────────────────────────────────────────────────────────────────────────┘
```

Key decisions:

| Decision | Why |
|----------|-----|
| API on `api.` subdomain | Clean separation of static site and API; JWT stateless auth means no same-origin cookie concerns |
| nginx as reverse proxy | Handles TLS, gzip, static caching, security headers in one place |
| Postgres has **no published port** | Only reachable from inside the Docker network — cannot be attacked from the internet |
| Backend bound to `127.0.0.1:8081` only | Same reason; nginx is the single public entry point |
| Flyway runs at startup | Schema migrations apply automatically on every deploy (`V1`–`V11` currently) |

---

## 2. Prerequisites

- A VPS with at least **1 vCPU / 1 GB RAM / 20 GB disk** (2 GB RAM recommended). Ubuntu 22.04 or 24.04.
- A domain you control (registrar dashboard access: Namecheap, Cloudflare, GoDaddy, …).
- A [Google Cloud project](https://console.cloud.google.com) **only if** you want Google sign-in in production.
- SSH access to the VPS (key-based recommended).
- Locally: Docker Desktop (for building the image), Node.js ≥ 18 (Angular build), JDK 17.

---

## 3. DNS setup

In your registrar's DNS panel, create **two A records** pointing to your VPS public IP:

| Type | Name | Value | TTL |
|------|------|-------|-----|
| A | `@` (or `newworldday.com`) | `203.0.113.10` (your VPS IP) | 300 |
| A | `api` | `203.0.113.10` (same VPS IP) | 300 |

If your registrar proxies DNS (e.g. Cloudflare "orange cloud"), either:

- Set both records to **DNS only** (grey cloud) — simplest, Let's Encrypt HTTP-01 works out of the box, **or**
- Keep proxying and switch certbot to the DNS-01 challenge. This guide assumes **DNS only**.

Verify propagation before continuing (can take minutes to hours):

```bash
dig +short newworldday.com
dig +short api.newworldday.com
# both should print your VPS IP
```

---

## 4. Required code changes before deploy

### 4.1 Lock down CORS (required)

`SecurityConfig` currently allows all origins. For production the frontend origin must be explicit — `https://newworldday.com` calling `https://api.newworldday.com` is a cross-origin request, so CORS must match exactly (scheme + host, **no trailing slash**).

Make the allowed origins configurable. **Important:** inject via a `@Bean` method parameter, not a field — `@Value` on a field does not survive Lombok's `@RequiredArgsConstructor` constructor wiring (Spring would hunt for a `List<String>` bean and fail at boot). This is already implemented in `SecurityConfig`:

```java
// identity/infrastructure/config/SecurityConfig.java

@Bean
public CorsConfigurationSource corsConfigurationSource(
        @Value("${app.cors.allowed-origins:http://localhost:4200}") List<String> allowedOrigins) {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(allowedOrigins);
    configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("*"));
    configuration.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
}
```

Note the change from `setAllowedOriginPatterns(List.of("*"))` to `setAllowedOrigins(...)`: when `allowCredentials(true)` is set, a wildcard origin is not a valid production posture — browsers reject `Access-Control-Allow-Origin: *` on credentialed requests.

Dev default is `http://localhost:4200` (Angular dev server), so local development works with no extra configuration. Production overrides via the `prod` profile (`application-prod.properties`):

```properties
app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:https://newworldday.com}
```

> ⚠️ Multiple origins go comma-separated in the property value — Spring's conversion splits them into the `List<String>` automatically (e.g. `CORS_ALLOWED_ORIGINS=https://newworldday.com,https://www.newworldday.com`).

### 4.2 Production properties file (recommended)

Create `src/main/resources/application-prod.properties`:

```properties
# Production overrides — activated with SPRING_PROFILES_ACTIVE=prod.
# All secrets injected via environment variables; nothing sensitive in this file.

spring.datasource.url=jdbc:postgresql://postgres:5432/quizlet_fake
spring.datasource.username=${POSTGRES_USER}
spring.datasource.password=${POSTGRES_PASSWORD}

# Fail fast on schema drift; Flyway still owns migrations.
spring.jpa.hibernate.ddl-auto=validate

app.jwt.secret=${JWT_SECRET}
app.google.client-id=${GOOGLE_CLIENT_ID:}
app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:https://newworldday.com}

# Quieter logs in production
spring.jpa.properties.hibernate.format_sql=false
logging.level.org.hibernate.SQL=warn
```

Notes:

- The datasource host is `postgres` — the Docker compose service name, resolved on the internal Docker network.
- Do **not** set `server.port` here; it stays `8081` from the base file, which compose maps to host `127.0.0.1:8081`.

### 4.3 Verify tests still pass

```bash
./gradlew test
```

All 211 tests must stay green before you build the production image.

---

## 5. Backend: Dockerfile + production compose

### 5.1 Backend `Dockerfile` (repo root)

Create `Dockerfile`:

```dockerfile
# ---- Build stage ----
FROM gradle:8.10-jdk17 AS build
WORKDIR /workspace
COPY build.gradle settings.gradle ./
COPY gradle ./gradle
# Pre-fetch dependencies so source edits don't invalidate the dependency cache
RUN gradle dependencies --no-daemon || true
COPY src ./src
RUN gradle bootJar --no-daemon

# ---- Runtime stage ----
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=build /workspace/build/libs/*.jar app.jar
USER spring
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
```

The final image runs as a non-root user and contains only the JRE — roughly 200 MB.

Test the build locally:

```bash
docker build -t quizlet-api:local .
```

### 5.2 Production compose: `docker/docker-compose.prod.yml`

```yaml
# Production stack for quizlet-fake.
#
# Usage (on the VPS, from the docker/ directory):
#   docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
#
# Requires a .env.prod file next to this one — see docs/DEPLOYMENT.md §9.

services:
  postgres:
    image: postgres:15-alpine
    container_name: quizlet-postgres-prod
    environment:
      POSTGRES_USER: ${POSTGRES_USER}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
      POSTGRES_DB: quizlet_fake
    volumes:
      - postgres_data_prod:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_USER} -d quizlet_fake"]
      interval: 10s
      timeout: 5s
      retries: 5
      start_period: 10s
    restart: unless-stopped
    # NOTE: no "ports:" on purpose. Postgres is reachable ONLY inside the
    # compose network. For manual inspection use:
    #   docker exec -it quizlet-postgres-prod psql -U <user> -d quizlet_fake

  api:
    image: quizlet-api:latest
    container_name: quizlet-api-prod
    depends_on:
      postgres:
        condition: service_healthy
    environment:
      SPRING_PROFILES_ACTIVE: prod
      POSTGRES_USER: ${POSTGRES_USER}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
      JWT_SECRET: ${JWT_SECRET}
      GOOGLE_CLIENT_ID: ${GOOGLE_CLIENT_ID:-}
      CORS_ALLOWED_ORIGINS: ${CORS_ALLOWED_ORIGINS:-https://newworldday.com}
    ports:
      - "127.0.0.1:8081:8081"
    restart: unless-stopped

volumes:
  postgres_data_prod:
```

Key properties:

- Postgres **not published** — no way in from outside the host.
- API published to **`127.0.0.1` only** — nginx proxies to it; the internet cannot reach :8081 directly.
- `restart: unless-stopped` survives VPS reboots.

---

## 6. Frontend: production build

The Angular app lives in its **own repository** (adjust paths as needed). Two things must change for production:

### 6.1 Point the app at the production API

Use Angular environments (`src/environments/environment.prod.ts` in the FE repo):

```typescript
export const environment = {
  production: true,
  apiUrl: 'https://api.newworldday.com/api',
};
```

If the FE currently hardcodes `http://localhost:8081/api`, refactor HTTP calls to read `environment.apiUrl` (typically via an interceptor or a base-API service). Build with `ng build --configuration production` so the prod environment is baked in.

> If you keep the app at `environment.ts` for dev and add `environment.prod.ts`, `ng build` (production is the default configuration) picks the right one automatically.

### 6.2 Google sign-in origin (if used)

In [Google Cloud console](https://console.cloud.google.com/apis/credentials) → your OAuth client:

- **Authorized JavaScript origins**: add `https://newworldday.com` (keep `http://localhost:4200` for dev).
- The backend's `GOOGLE_CLIENT_ID` must be the **same client ID** the frontend uses — the ID token's `aud` claim must match it or verification fails (401).

### 6.3 Build and transfer

```bash
# In the FE repo
ng build --configuration production
# Output lands in dist/<project-name>/browser (Angular 17+) — check your angular.json
ls dist/*/browser
```

Transfer to the VPS (from your machine):

```bash
rsync -avz --delete dist/*/browser/ user@YOUR_VPS_IP:/var/www/quizlet-fake/frontend/
```

---

## 7. VPS: server preparation

SSH in and run as a sudo user.

### 7.1 Base packages + firewall

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y nginx certbot python3-certbot-nginx curl git

# Firewall: allow ssh, http, https only
sudo ufw allow OpenSSH
sudo ufw allow 'Nginx Full'
sudo ufw --force enable
sudo ufw status
```

### 7.2 Docker

```bash
# Official convenience script (Docker Engine + Compose plugin)
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
# Log out and back in for the group change
docker --version && docker compose version
```

### 7.3 Directory layout

```bash
sudo mkdir -p /opt/quizlet-fake/docker /var/www/quizlet-fake/frontend
sudo chown -R $USER:$USER /opt/quizlet-fake /var/www/quizlet-fake
```

---

## 8. VPS: nginx + TLS

### 8.1 nginx site config

Create `/etc/nginx/sites-available/quizlet-fake`:

```nginx
# --- API: api.newworldday.com → Spring Boot on 127.0.0.1:8081 ---
server {
    listen 80;
    server_name api.newworldday.com;

    location / {
        proxy_pass http://127.0.0.1:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 60s;
    }
}

# --- Frontend: newworldday.com → Angular static files ---
server {
    listen 80;
    server_name newworldday.com www.newworldday.com;

    root /var/www/quizlet-fake/frontend;
    index index.html;

    # Angular routing: unknown paths serve index.html (client-side router takes over)
    location / {
        try_files $uri $uri/ /index.html;
    }

    # Hashed static assets are immutable — cache hard
    location ~* \.(js|css|woff2?|png|jpe?g|svg|ico)$ {
        expires 30d;
        add_header Cache-Control "public, immutable";
    }

    # Never cache the shell — new deploys must be picked up
    location = /index.html {
        add_header Cache-Control "no-cache";
    }

    gzip on;
    gzip_types text/plain text/css application/javascript application/json image/svg+xml;
}
```

Enable it:

```bash
sudo ln -s /etc/nginx/sites-available/quizlet-fake /etc/nginx/sites-enabled/quizlet-fake
sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t && sudo systemctl reload nginx
```

At this point both domains respond over plain HTTP. Certbot converts them to HTTPS next.

### 8.2 TLS with certbot (Let's Encrypt)

```bash
sudo certbot --nginx -d newworldday.com -d www.newworldday.com -d api.newworldday.com
```

Certbot rewrites the nginx config: adds :443 server blocks, redirects :80 → :443, installs the renewal timer. Verify auto-renewal:

```bash
sudo certbot renew --dry-run
systemctl list-timers | grep certbot
```

Rate limit note: Let's Encrypt allows ~5 duplicate certificates/week. Use `--dry-run` against the staging endpoint when experimenting, and only run the real command when DNS already resolves.

---

## 9. Secrets and environment variables

### 9.1 Generate strong secrets

On the VPS (or locally, then transfer):

```bash
# JWT secret — Base64 of 64 random bytes (512 bits, comfortably above the 256-bit minimum)
openssl rand -base64 64
# DB password — 32 random URL-safe chars
openssl rand -base64 24 | tr '/+' '_-'
```

### 9.2 `.env.prod`

Create `/opt/quizlet-fake/docker/.env.prod` on the VPS:

```bash
POSTGRES_USER=quizlet_prod
POSTGRES_PASSWORD=<generated-db-password>
JWT_SECRET=<generated-jwt-secret>
GOOGLE_CLIENT_ID=<your-oauth-client-id>.apps.googleusercontent.com
CORS_ALLOWED_ORIGINS=https://newworldday.com
```

Lock it down:

```bash
chmod 600 /opt/quizlet-fake/docker/.env.prod
```

`.env.prod` must **never** be committed. Add to `.gitignore`:

```gitignore
docker/.env.prod
```

### 9.3 JWT secret requirements

The jwt secret must decode to **≥ 256 bits** (this is validated at runtime — a short secret makes token signing fail). `openssl rand -base64 64` satisfies this. Rotating the secret invalidates all existing access tokens; users are redirected to login by the FE's 401 handling. Refresh tokens are opaque DB rows, unaffected.

---

## 10. Deploy procedure

Full first deploy, in order:

```bash
# ── On your machine ────────────────────────────────────────────────
# 1. Backend image + tests green (§4.3, §5.1)
cd /path/to/quizlet_fake
./gradlew test
docker build -t quizlet-api:latest .
docker save quizlet-api:latest | gzip > quizlet-api.tar.gz

# 2. Frontend build (§6.3)
cd /path/to/frontend-repo
ng build --configuration production

# ── Transfer to VPS ────────────────────────────────────────────────
scp quizlet-api.tar.gz user@YOUR_VPS_IP:/opt/quizlet-fake/
scp docker/docker-compose.prod.yml user@YOUR_VPS_IP:/opt/quizlet-fake/docker/
rsync -avz --delete dist/*/browser/ user@YOUR_VPS_IP:/var/www/quizlet-fake/frontend/
rsync -avz src/main/resources/application-prod.properties user@YOUR_VPS_IP:/opt/quizlet-fake/

# ── On the VPS ─────────────────────────────────────────────────────
cd /opt/quizlet-fake
docker load < quizlet-api.tar.gz && rm quizlet-api.tar.gz

# application-prod.properties must be inside the image OR mounted.
# Simplest: bake it in at build time (recommended — §4.2 file lives in
# src/main/resources, so `docker build` already includes it and
# SPRING_PROFILES_ACTIVE=prod activates it automatically).

# Create .env.prod (§9.2), then:
cd docker
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d

# Watch startup — Flyway migrations run here (V1–V11)
docker logs -f quizlet-api-prod
# Wait for: "Successfully applied ... migrations" and "Started QuizletFakeApplication"
```

> If `application-prod.properties` was NOT baked into the image (built before you created the file), rebuild the image and redeploy — do not mount properties files manually; the image is the single source of truth.

---

## 11. Verify: smoke test checklist

Run from your machine once `docker logs` shows a clean startup.

| # | Check | Command / action | Expected |
|---|-------|------------------|----------|
| 1 | API up through TLS | `curl -s https://api.newworldday.com/api/decks/search?q=` | HTTP 200, JSON body |
| 2 | Cert valid | `curl -vI https://api.newworldday.com` | `SSL certificate verify ok` |
| 3 | Register | FE: create account with username/password | Logged in, tokens stored |
| 4 | Login | FE: log out, log back in | Works |
| 5 | Google sign-in | FE: "Sign in with Google" (if enabled) | Works; 401 = check `GOOGLE_CLIENT_ID` (§6.2) |
| 6 | Create deck + cards | FE: create private deck, add a card | Works |
| 7 | Public visibility | Incognito window: browse public decks anonymously | Visible without login |
| 8 | Private guard | Incognito: `curl -s https://api.newworldday.com/api/decks/me` | 403 |
| 9 | Study flow | FE: run an MCQ round on a deck | Progress persists after reload |
| 10 | SRS review | FE: review due cards, check due count | Persists after reload |
| 11 | Favorites | FE: favorite a deck, check favorites list | Persists |
| 12 | Fork | FE: fork a public deck | New private deck, all cards copied |
| 13 | Frontend routing | FE: hard-refresh `https://newworldday.com/decks/1` | Page loads (nginx `try_files`) |
| 14 | CORS | Check browser console on FE for CORS errors | None |
| 15 | Postgres not exposed | `nc -zv YOUR_VPS_IP 5432` | `Connection refused` |
| 16 | API not directly exposed | `nc -zv YOUR_VPS_IP 8081` | `Connection refused` |

All 16 pass = production-ready.

---

## 12. Updating the app later

Backend change:

```bash
# Machine: build + test + ship
./gradlew test
docker build -t quizlet-api:latest .
docker save quizlet-api:latest | gzip > quizlet-api.tar.gz
scp quizlet-api.tar.gz user@YOUR_VPS_IP:/opt/quizlet-fake/

# VPS: swap + restart (Flyway applies any new migrations on boot)
cd /opt/quizlet-fake
docker load < quizlet-api.tar.gz
cd docker
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d api
docker logs -f quizlet-api-prod
```

Frontend change:

```bash
# Machine
ng build --configuration production
rsync -avz --delete dist/*/browser/ user@YOUR_VPS_IP:/var/www/quizlet-fake/frontend/
```

Future improvement (optional): push the image to Docker Hub or GitHub Container Registry instead of `docker save`/`scp`, and let the VPS `docker pull`. At that point a GitHub Actions workflow on merge to `main` gives you push-button deploys.

---

## 13. Operations: backups, logs, troubleshooting

### 13.1 Database backups

```bash
# Manual backup (VPS) — dumps to a timestamped file
docker exec quizlet-postgres-prod pg_dump -U quizlet_prod quizlet_fake | gzip > ~/backup_$(date +%F_%H%M).sql.gz

# Daily 3am backup via cron (crontab -e), keep 7
0 3 * * * docker exec quizlet-postgres-prod pg_dump -U quizlet_prod quizlet_fake | gzip > /opt/quizlet-fake/backups/db_$(date +\%F).sql.gz && find /opt/quizlet-fake/backups -name 'db_*.sql.gz' -mtime +7 -delete
```

Restore (wipes current data — double-check before running):

```bash
gunzip -c backup_file.sql.gz | docker exec -i quizlet-postgres-prod psql -U quizlet_prod -d quizlet_fake
```

Consider also copying backups off the VPS (S3, Backblaze, or `rsync` to your machine) — a backup on the same disk as the database is not a real backup.

### 13.2 Logs

```bash
docker logs quizlet-api-prod --tail 200          # API
docker logs quizlet-postgres-prod --tail 50      # DB
docker compose -f docker-compose.prod.yml logs -f api
```

### 13.3 Troubleshooting quick table

| Symptom | Likely cause | Fix |
|---------|--------------|-----|
| API container exits right after start | DB not healthy yet, or bad env var | `docker logs quizlet-api-prod`; compose `depends_on: service_healthy` already orders this |
| `Migration checksum mismatch` on boot | A previously-applied Flyway file was edited | Never edit applied migrations; add a new `V12__...` instead |
| `Schema validation failed` on boot | Entity changed without migration | Add a Flyway migration for the change |
| FE: CORS errors in console | `CORS_ALLOWED_ORIGINS` mismatch | Must equal FE origin exactly: scheme + host, no trailing slash |
| Google sign-in 401 | `GOOGLE_CLIENT_ID` missing/mismatched, or FE origin not in Authorized JavaScript origins | §6.2 |
| Login works but every API call 401s | JWT_SECRET changed since tokens were issued, or clock skew | Users just re-login; if persistent, check VPS time (`timedatectl`) |
| 502 from nginx | API container down or not listening | `docker ps`; `curl http://127.0.0.1:8081/api/decks/search?q=` on the VPS |
| Site loads but assets 404 | rsync path wrong / `dist` folder structure differs | Check Angular output dir in `angular.json`, re-rsync |

### 13.4 Monitoring (minimum viable)

- `uptime` / memory: `free -h`, `df -h` weekly glance — 1 GB VPS fills up fast (docker images, logs).
- Disk hygiene: `docker system prune -f` monthly (removes dangling images).
- Optional: [UptimeRobot](https://uptimerobot.com) free monitor on `https://api.newworldday.com/api/decks/search?q=` → email on downtime.

---

## Appendix A: first-deploy checklist (condensed)

- [ ] DNS: `A @` + `A api` → VPS IP, resolves (`dig`)
- [ ] CORS locked down in `SecurityConfig` (§4.1)
- [ ] `application-prod.properties` created (§4.2)
- [ ] `./gradlew test` green (§4.3)
- [ ] Backend `Dockerfile` builds locally (§5.1)
- [ ] FE `environment.prod.ts` points at `https://api.newworldday.com/api` (§6.1)
- [ ] VPS: nginx + certbot + docker installed, ufw on (§7)
- [ ] nginx site enabled, certbot issued certs (§8)
- [ ] `.env.prod` with generated secrets, chmod 600 (§9)
- [ ] First `docker compose up -d` clean startup, migrations applied (§10)
- [ ] Smoke test 16/16 (§11)
- [ ] Cron backup configured (§13.1)
