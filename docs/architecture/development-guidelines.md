# Development Guidelines — quizlet-fake

How to add/modify code in the DDD + Hexagonal codebase without breaking the seams.

## Adding a feature (typical path)

1. **Domain first** — if new business rules appear, put them in the owning context's
   `domain/model` as aggregate methods or factories. Keep `Instant now` a parameter.
2. **Port in** — declare/extend a `application/port/in` interface for the use case.
3. **Service** — implement in `application/service` (`@Service`, `@Transactional` at
   the same boundaries as sibling use cases).
4. **Adapter in** — thin controller in `infrastructure/adapter/in/web`: map request
   DTO → port call → response DTO. Unwrap `@AuthenticationPrincipal UserPrincipal`
   **defensively (`currentUser != null ? … : null`) on public GET endpoints only**.
5. **Port out** (if persistence/security/mail needed) — interface in
   `application/port/out`; implement in `infrastructure/adapter/out/*` with an
   entity + mapper. Never leak JPA entities past the adapter.
6. **Tests** — unit tests with mocked ports (use case) + pure domain tests. No
   Spring context needed; run with `./gradlew test`.

## Conventions

- **DTOs** are records with static `from(...)` factories where they wrap domain models.
- **Mapping**: adapters own entity ⇄ domain mappers (static, null-safe). Domain never maps.
- **Transactions**: `@Transactional` on use-case methods (write) / `readOnly = true`
  (read). `open-in-view=false` — load lazy relations inside the service transaction.
- **IDs are `Long`** value references across contexts (no synthetic VO wrappers —
  deliberate, avoids over-engineering).
- **Lombok**: `@Getter @Builder` on domain models; entities may use `@Setter` too.
  Boolean field `isPublic` → setter is `setPublic()`, builder method `isPublic()`.
- **Errors**: throw the four `shared.domain.exception` types; `GlobalExceptionHandler`
  owns status mapping. Never build `ErrorResponse` in services.

## Gotchas (live dangerously learned)

- **Flyway owns the schema** (`ddl-auto=validate`). New tables referencing
  `cards`/`decks` MUST add `ON DELETE CASCADE` FKs (see migration V8 rationale).
- **Transient entities are not dirty-checked** — newly built aggregates must be
  `save()`d explicitly (review/study stores do this).
- **`.toList()` returns an immutable list** — `Collections.shuffle` on it throws
  `UnsupportedOperationException`; copy into `new ArrayList<>` first.
- **Mockito**: never mix a raw value with `any()` in the same stub — wrap raws in `eq()`.
- **`revokeAllForUser` needs `REQUIRES_NEW`** — the 401 thrown right after would
  otherwise roll back the revocation.
- **Deck-deletion learner snapshot must run in-transaction** — the study/review rows
  are cascade-deleted at commit; the mail fires AFTER_COMMIT.
- **Security matcher order is behavior**: `/api/decks/*/study/**` and
  `GET /api/decks/me` rules sit BEFORE public `GET /api/decks/**` (first match wins).
- **Boot 3.3.4 BOM does not manage `spring-boot-starter-flyway`** — declare
  `org.flywaydb:flyway-core` + `flyway-database-postgresql` directly.
- **Port 8081** (8080 = local Jenkins). Postgres runs in Docker (`docker/`).

## Testing

- **Use-case tests**: `@ExtendWith(MockitoExtension.class)`, mock the out-ports,
  build real domain objects via builders. Co-located in `application/service`.
- **Domain tests**: plain JUnit + AssertJ, no mocks needed (pure classes).
- **Pin algorithm behavior**: scheduling/grading/state-machine tests assert exact
  numbers (interval days, ease deltas) so refactors cannot silently change behavior.
- All 90 tests run without a Spring context — keep it that way until Testcontainers
  coverage is added for repositories/security.
