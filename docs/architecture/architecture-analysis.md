# Architecture Analysis — quizlet-fake (Phase 1)

Analysis of the codebase **before** any refactoring. Baseline: `./gradlew test` → **38 tests, 0 failures** on commit `f3987e9` branch `fix/add-endpoint-save-card-ids-list`.

---

## 1. Current state

### 1.1 Stack

| Aspect | Value |
|---|---|
| Framework | Spring Boot 3.3.4, Java 17, Gradle 8.14.3 |
| Persistence | PostgreSQL 15 (Docker), Spring Data JPA / Hibernate, Flyway-owned schema (`ddl-auto=validate`), 8 migrations (V1–V8) |
| Security | Spring Security 6.3, stateless JWT (jjwt 0.12.6, HS256), opaque rotating refresh tokens |
| Port | 8081 |
| Misc | Lombok, jakarta validation, `@Async` for mail, `open-in-view=false` |

### 1.2 Current package structure (package-by-layer)

```
com.example.quizlet
├── controller/        DeckController, CardController, AuthController, StudyController, ReviewController
├── service/           DeckService, CardService, AuthService, StudyService, ReviewService (interfaces)
│   ├── impl/          …ServiceImpl (5)
│   └── mail/          MailService + impl/LoggingMailService
├── repository/        7 Spring Data JPA interfaces
├── entity/            User, Role, Deck, Card, CardProgress, StudyAttempt, StudyMode,
│                      UserCardProgress, ReviewStatus, ReviewQuality, RefreshToken
├── dto/               auth/, deck/, card/, study/, review/ (Java records, from(entity) factories)
├── security/          JwtService, JwtAuthenticationFilter
├── config/            SecurityConfig, AsyncConfig
├── exception/         ResourceNotFoundException, DuplicateResourceException, GlobalExceptionHandler
├── event/             DeckDeletedEvent, DeckDeletedListener (@Async + AFTER_COMMIT)
├── srs/               ReviewSchedulingPolicy, Sm2SchedulingPolicy, SrsSchedule (record)
└── learning/          WordState, VocabularyCard, StudySet, LearningDemo (pure reference impl, no Spring)
```

### 1.3 REST surface (must not change)

| Endpoint | Auth | Notes |
|---|---|---|
| `POST /api/auth/register` | public | 201 + token pair |
| `POST /api/auth/login` | public | username **or** email, 401 uniform error |
| `POST /api/auth/refresh` | public | rotation; reuse of burnt token ⇒ revoke all user tokens |
| `POST /api/auth/logout` | public | idempotent 204 |
| `GET /api/decks/search` | public | page JSON |
| `GET /api/decks/me` | JWT | rule ordered **before** wildcard (recent NPE fix) |
| `GET /api/decks/{id}` | public/owner | private decks hidden as 404 |
| `POST/PUT/DELETE /api/decks…` | JWT owner | |
| `GET /api/decks/{deckId}/cards` | public/owner | |
| `POST/PUT/DELETE /api/decks/{deckId}/cards/{cardId}` | JWT owner | |
| `GET /api/decks/{deckId}/study/quiz` | JWT | matched before `GET /api/decks/**` permitAll |
| `POST /api/decks/{deckId}/study/answer` | JWT | server-side grading |
| `GET /api/decks/{deckId}/study/progress` | JWT | |
| `POST /api/decks/{deckId}/study/cards/{cardId}/star` | JWT | |
| `GET /api/reviews/due` | JWT | limit clamp 1..100 |
| `POST /api/reviews/{cardId}` | JWT | quality 1–4, SM-2 |
| `POST /api/reviews/{cardId}/save` | JWT | idempotent due-now |
| `POST /api/reviews/decks/{deckId}/enroll` | JWT | declared before `/{cardId}` |
| `GET /api/reviews/saved` | JWT | all queued card IDs |
| `DELETE /api/reviews/{cardId}` | JWT | no-op if absent |

### 1.4 Database (Flyway owns schema — must not change)

`users`, `decks` (FK creator_id), `cards` (FK deck_id), `card_progress` (UNIQUE user_id+card_id),
`study_attempts` (FK user/card/deck/selected_card + V8 `ON DELETE CASCADE`), `user_card_progress`
(UNIQUE user_id+card_id, column `interval_days` — `INTERVAL` is reserved), `refresh_tokens`
(UNIQUE `token_hash`).

### 1.5 Transaction map (must preserve)

| Location | Annotation | Why |
|---|---|---|
| Deck/Card/Study/Review `@Transactional` methods | yes / `readOnly=true` for queries | write orchestration, lazy `deck.getCards()` fetched inside tx |
| `AuthServiceImpl.register/refresh/logout` | `@Transactional` | user save + token issue atomic |
| `AuthServiceImpl.login` | **none** | read-only + `AuthenticationManager` |
| `RefreshTokenRepository.revokeAllForUser` | `@Transactional(REQUIRES_NEW)` | caller throws 401 right after — must not roll back revocation |
| `DeckServiceImpl.delete` | `@Transactional` | publishes `DeckDeletedEvent` in-tx; listener fires AFTER_COMMIT, async |

### 1.6 Existing tests

4 unit-test classes (904 lines, 38 tests): `StudyServiceImplTest` (15), `RefreshTokenServiceImplTest` (10),
`AuthServiceImplTest` (8), `DeckServiceImplTest` (5). Style: Mockito mocks at repository boundaries,
real entities via Lombok builders, AssertJ. No integration/web-layer tests.

---

## 2. Identified bounded contexts

Dependencies flow: **study → catalog**, **review → catalog**, all → identity (User). No cycles.

### BC-1 Identity & Access (`identity`)
- **Model:** `User`, `Role`, `RefreshToken` (hash-only storage, rotation, reuse detection).
- **Behavior:** register (uniqueness checks), login (username or email, uniform 401), refresh rotation, logout, JWT issue/verify, BCrypt.
- **Data:** `users`, `refresh_tokens`.
- **Domain rules in code:** refresh-token lifecycle (`isRevoked/isExpired/revoke`), uniform bad-credentials message (anti user-enumeration), reuse detection kills all sessions.

### BC-2 Catalog (`catalog`)
- **Model:** `Deck` (aggregate root, owns `Card` children — cascade ALL + orphanRemoval, `@OrderBy("id ASC")`), `Card`.
- **Behavior:** deck CRUD (ownership guards, public/private visibility), card CRUD nested in deck, public search (title/category LIKE), "my decks" page.
- **Data:** `decks`, `cards`.
- **Cross-cutting:** deck-deletion notification → `DeckDeletedEvent` (in-tx publish, AFTER_COMMIT async listener) → `MailService` (logging impl). Learner snapshot = distinct users from `study_attempts` ∪ `card_progress` ∪ `user_card_progress` (owner excluded, dedup by id).

### BC-3 Study / MCQ learning (`study`)
- **Model:** `CardProgress` (per-user/card state machine: `NOT_LEARNED → STILL_LEARNING → MASTERED`, streak ≥ 2, wrong = demote MASTERED + reset streak, star flag), `StudyAttempt` (append-only history), `StudyMode`, `WordState`.
- **Behavior:** MCQ quiz generation (prompt=definition, 4 options, distractors from same deck, correct answer never sent), server-side grading, progress aggregation (percent = mastered/total, 1 decimal), star toggle.
- **Data:** `card_progress`, `study_attempts`.
- **Depends on catalog:** deck visibility check + deck cards.

### BC-4 Spaced Repetition / SRS (`review`)
- **Model:** `UserCardProgress` (interval_days, repetition, ease 2.5 init clamp [1.3, 2.8], next_review_date, status NEW/LEARNING/REVIEW/MASTERED@≥21d), `ReviewQuality` (1–4), `ReviewStatus`, `SrsSchedule` (immutable VO).
- **Behavior:** SM-2 policy (**already a pure strategy**: `ReviewSchedulingPolicy` + `Sm2SchedulingPolicy`), due queue (oldest first, limit 1..100), save/enroll (idempotent due-now), unsave, saved-ids list.
- **Data:** `user_card_progress`.
- **Depends on catalog:** card existence + deck visibility.
- **Independence note:** SRS state is deliberately independent of MCQ `card_progress` (two learn modes share nothing).

### Shared kernel
- `ResourceNotFoundException`, `DuplicateResourceException`, `GlobalExceptionHandler` (ErrorResponse JSON shape `{timestamp,status,error,message,path}`), Spring `@Async` config, CORS, `learning/` reference model.

---

## 3. Aggregate boundaries (current, verified against code)

| Aggregate | Root | Members | Notes |
|---|---|---|---|
| Deck | `Deck` | `Card` list (cascade/orphanRemoval) | Deck delete sweeps cards; DB-level V8 cascades sweep study rows |
| User | `User` | `RefreshToken` rows | |
| CardProgress | `CardProgress` | — | refs user_id, card_id by FK |
| UserCardProgress | `UserCardProgress` | — | refs user_id, card_id by FK |
| StudyAttempt | `StudyAttempt` | — | event-like record, denormalized deck_id |

## 4. Architectural problems

1. **Package-by-layer, not by domain.** Business concepts are spread across 10 technical packages; no bounded-context boundary is visible or enforced. Everything is importable from everything.
2. **Domain ↔ infrastructure fusion.** Entities carry JPA annotations, `User` also implements Spring Security `UserDetails`, `RefreshTokenServiceImpl` (business: rotation policy) is inseparable from Spring `@Service`/`@Transactional` semantics. Domain layer as spec requires (no Spring/JPA/Hibernate in domain) does not exist.
3. **Business logic split between service and entity.** Good parts already exist: `CardProgress.recordCorrect/recordIncorrect`, `RefreshToken.revoke`, `UserCardProgress.applySchedule`, SM-2 pure policy. But orchestration services mix use-case flow, persistence access and authorization checks in one class (`ReviewServiceImpl.getVisibleCard`, `DeckServiceImpl.getOwned/getViewable`).
4. **Cross-context coupling through concrete services.** `StudyServiceImpl`, `ReviewServiceImpl`, `CardServiceImpl` inject `DeckService` directly (implementation-visible dependency of one context on another) instead of a published narrow port ("can user V view deck X").
5. **`learning/` package duplicates domain logic.** `VocabularyCard` duplicates `CardProgress`'s state machine verbatim; `WordState` lives outside the entities that persist it; `LearningDemo` is a `main()` demo with zero production callers.
6. **Repositories leak Spring Data into every layer** — acceptable in layered style, but with no interface anywhere except the services, there is no seam for hexagonal ports.
7. **DTOs share one technical package** for five contexts; `from(entity)` factories make response shaping an entity concern in the web layer.
8. **Security matcher ordering is behavior.** `/api/decks/*/study/**` and `/api/decks/me` rules must stay ordered before the public `GET /api/decks/**` permitAll — documented gotcha, easy to break in a mechanical refactor.

## 5. What is already good (keep)

- Interface + impl split for the 5 services (seeds for inbound ports).
- Pure SM-2 strategy (`ReviewSchedulingPolicy`) — textbook domain service, zero changes needed to its math.
- `MailService` interface + logging impl — already a port/adapter pair.
- `DeckDeletedEvent` AFTER_COMMIT + async — correct transactional-outbox-lite pattern.
- Domain behavior already inside entities (state machines, schedule application).
- Exception → HTTP mapping centralized in one advice with stable JSON shape.
- Unit tests mock repositories — they translate almost 1:1 to mocking ports.

## 6. Refactoring strategy (summary — details in architecture-overview.md)

1. **Pragmatic DDD, 4 bounded contexts** (`identity`, `catalog`, `study`, `review`) + `shared` kernel, package-per-context.
2. **Pure domain layer per context** (no Spring/JPA/jakarta imports). Persistence gets its own JPA entities + mappers in infrastructure adapters. This is the biggest mechanical cost (~12 entities doubled) but is mandated by the dependency rules; no behavior change.
3. **Application layer** = existing services renamed to use-case flow: inbound ports (`*UseCase`-shaped interfaces, keeping current names to limit churn), outbound ports (repositories, mail, token issuer, credentials verifier).
4. **Infrastructure** = controllers (in-web), Spring Data repos + JPA entities + mappers (out-persistence), JWT filter chain + `UserDetails` adapter (security), logging mail (out-external), Spring event plumbing.
5. **Cross-context access only via application ports** (e.g. study/review call a catalog port for deck visibility — logic moves into the `Deck` domain model).
6. **Order of migration (each step compiles + tests green):** shared → identity → catalog → study → review → cleanup (`learning/` deletion is a documented decision, see §7).
7. **Behavior-freeze checklist per step:** same endpoints/JSON, same status codes, same exception→status mapping, same transaction annotations (incl. `REQUIRES_NEW`), same security rule order, same log output of the dev mail service.

## 7. Issues / decisions requiring explicit sign-off

| # | Decision | Rationale | Risk |
|---|---|---|---|
| D1 | Delete `learning/` package (keep `WordState` as the study domain enum) | `VocabularyCard`/`LearningDemo` duplicate the live state machine 1:1 with no production caller; duplication is what the refactor must remove. Rules are preserved verbatim in `CardProgress` + covered by new domain tests. | Low — reference code only. **Flagged per constraint "do not remove features": it removes reference/demo code, not a feature.** |
| D2 | Domain model separated from JPA entities (mapper layer) | Mandated by the target dependency rules (domain must not depend on JPA/Hibernate). | Mapping bugs (null fields, collections) — mitigated by existing tests + new domain tests; no API/DB change. |
| D3 | Repository ports live in `application/port/out` (not `domain/repository`) and may use Spring Data `Page/Pageable` | The public JSON contract is Spring Data page format; a custom pagination abstraction would be over-engineering (constraint 7/8). Domain stays framework-free; application layer legitimately orchestrates with Spring. | None at runtime; documented deviation from the template structure. |
| D4 | `UserDetails` moves off the domain `User` onto a security-adapter principal (`UserPrincipal` wrapper) | Domain purity; auth behavior unchanged (same filter chain, same credentials check, uniform 401). | Touches login path — covered by `AuthServiceImplTest` + new tests. |
