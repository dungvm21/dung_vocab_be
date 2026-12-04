---
name: run-tests
description: Run the test suite correctly on this machine (Docker Desktop socket/API quirks for Testcontainers, which suites need Docker vs not). Use before running tests, fixing CI-style failures, or verifying changes.
---

# Run Tests (this machine)

## Suite map (157 total, all green baseline)

| Suite | Count | Needs Docker |
|---|---|---|
| Unit (use-case + domain, no Spring) | 90 | no |
| Web `@WebMvcTest` (`*WebTest`) | 55 | no |
| Integration (`*FlywayMigrationTest`, `*RefreshTokenReuse*`, `*DeckDeletedEvent*`) | 6 | **yes** |
| ArchUnit (`architecture.ArchitectureTest`) | 6 | no |

## Commands

```bash
# everything
./gradlew test

# one class
./gradlew test --tests "com.example.quizlet.review.application.ReviewServiceTest"

# fast loop during dev (skip slow integration)
./gradlew test --tests "com.example.quizlet.catalog.*" --tests "com.example.quizlet.study.*"
```

## Docker/Testcontainers requirements (Docker Desktop 29 on this Mac)

Integration tests need Docker Desktop **running**. `build.gradle` test task already sets the workarounds — do not remove:

- `DOCKER_HOST` → `~/.docker/run/docker.sock` (NOT `/var/run/docker.sock`)
- `DOCKER_API_VERSION=1.44` (Docker Desktop rejects API < 1.44 with HTTP 400)
- `testcontainers.version = 1.21.3` override (BOM ships 1.19.8, too old)
- `src/test/resources/docker-java.properties` sets `api.version=1.44`

Symptoms if broken: `HTTP 400` on container `/info`, or socket connect failures.

Integration base: `support/IntegrationTestBase` starts static `postgres:15-alpine`. **DB persists across tests in a run** — tests must use unique values (`uniq()` helpers) for usernames/emails, never assume clean tables.

## Failure triage order

1. **ArchUnit failures** = architecture violation (domain imported Spring, application imported infrastructure, cross-context direct access). Fix the layering — don't weaken the rule without user approval.
2. **Web test 403/empty** = filter/principal setup wrong → see `write-web-test` skill gotchas.
3. **Integration flakiness** = leftover state → check `uniq()` usage before suspecting the code.
4. **`ddl-auto=validate` boot failure** = entity ↔ migration drift → see `add-migration` skill.
