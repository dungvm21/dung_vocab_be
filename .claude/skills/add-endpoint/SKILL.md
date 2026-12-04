---
name: add-endpoint
description: Add a new REST API endpoint in this DDD+hexagonal Spring Boot project. Covers the full layer flow (domain → port.in use case → application service → web controller → DTO → web test → docs). Use when the user asks to add/create an endpoint, API route, or controller action.
---

# Add Endpoint (hexagonal flow)

Contexts: `catalog` (decks/cards), `study` (MCQ), `review` (SRS), `identity` (auth), `shared`. Pick the owning context first — cross-context data access goes through application ports, NEVER direct entities/repos of another context.

## Layer flow (in order)

All paths relative to `src/main/java/com/example/quizlet/<context>/`:

1. **Domain** (`domain/model/`) — pure Java, no Spring/JPA/jakarta imports (ArchUnit enforces). Lombok allowed. Business rules live here, not in services.
2. **Use case port** (`application/port/in/`) — interface. Existing convention: controllers inject `XxxService`-named ports (e.g. `ReviewService`, `StudyService`). Keep that naming unless user says otherwise.
3. **DTOs** (`application/dto/`) — records. Add Bean Validation annotations (`@NotNull`, `@Min`, `@Size`…) on request DTOs; controller uses `@Valid`.
4. **Out-ports** (`application/port/out/`) — if you need persistence, define the contract here; implement in `infrastructure/adapter/out/persistence/` (entity + mapper + repository adapter).
5. **Service impl** (`application/service/`) — `@Service`, implements port.in. Orchestrates ports only.
6. **Controller** (`infrastructure/adapter/in/web/`) — `@RestController`, thin: unwrap principal, call use case, return DTO. No business logic.
7. **Web test** (`src/test/java/.../infrastructure/adapter/in/web/XxxControllerWebTest.java`) — see the `write-web-test` skill.
8. **Docs** — update `docs/BACKEND.md` endpoint table + architecture notes.

## Principal handling

- Controllers get `@AuthenticationPrincipal UserPrincipal currentUser` (from `identity.infrastructure.adapter.out.security`).
- `currentUser.getUserId()` for the id. Do NOT call `getId()`.
- On PUBLIC endpoints (anon allowed): `currentUser != null ? currentUser.getUserId() : null` — otherwise anon requests NPE.

## Security matcher order (SecurityConfig, identity/infrastructure/config/)

Matchers are evaluated in order. When adding a route:

- Authenticated route under a public prefix (e.g. `GET /api/decks/**` is public)? Add specific `.requestMatchers("/api/decks/me", "/api/decks/*/study/**").authenticated()` BEFORE the public rule.
- Existing precedent: `/api/decks/me`, `/api/decks/{id}/study/**` matchers sit before `GET /api/decks/**` permitAll.
- If you touch matcher order, run `SecurityMatcherOrderWebTest` and the affected controller web tests.
- Global fallback is `anyRequest().authenticated()` — plain new prefixes under `/api/**` need no config unless they must be public.

## Mapping pitfalls

- More-specific path mappings must be declared before path-variable mappings that could swallow them (e.g. `/decks/{deckId}/enroll` before `/{cardId}` in ReviewController).
- Path variables named `deckId`/`cardId` stay consistent across contexts.

## Error handling

- Throw domain/shared exceptions (`ResourceNotFoundException` from `shared/domain/exception`, Spring's `AccessDeniedException` for ownership violations). `GlobalExceptionHandler` (shared/infrastructure/web) maps them — do not add per-controller try/catch.
- Request body validation failures → 400 automatically via `@Valid`; do not hand-roll.

## Checklist before done

- [ ] `./gradlew test` green (esp. ArchUnit `ArchitectureTest` — it fails on layer violations, not compiles)
- [ ] New web test pins status + JSON shape for: happy path, anonymous 403, validation 400
- [ ] `docs/BACKEND.md` endpoint table row added
- [ ] No import from `infrastructure` inside `application` or `domain` (ArchUnit kills build)
