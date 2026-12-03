# Target Architecture — quizlet-fake (Phase 2 design, updated to as-built after Phases 3–5)

DDD + Hexagonal (Ports & Adapters) refactor of the layered monolith described in
`architecture-analysis.md`. **No endpoint, JSON contract, DB schema, or business rule changes.**

---

## 1. Bounded contexts

| Context | Subdomain | Aggregates | Owns (tables) |
|---|---|---|---|
| `identity` | core (auth) | `User`, `RefreshToken` | `users`, `refresh_tokens` |
| `catalog` | core (content) | `Deck` (root, owns `Card`) | `decks`, `cards` |
| `study` | core (MCQ learning) | `CardProgress`, `StudyAttempt` | `card_progress`, `study_attempts` |
| `review` | core (SRS) | `UserCardProgress` | `user_card_progress` |
| `shared` | generic | — | — |

Context dependency direction (compile-time, allowed only via application ports):

```
study ──▶ catalog.application (DeckAccessPort)
review ─▶ catalog.application (DeckAccessPort)
catalog ─▶ (nothing out of context; publishes DeckDeletedEvent)
identity ─▶ (nothing out of context)
all ──▶ shared (exceptions)
```

No cycles. Contexts never import each other's domain models or persistence.

## 2. Package structure (target)

```
com.example.quizlet
├── shared
│   ├── domain/exception/        ResourceNotFoundException, DuplicateResourceException
│   └── infrastructure/
│       ├── web/                 GlobalExceptionHandler, ErrorResponse
│       ├── config/              AsyncConfig, (CORS lives in SecurityConfig)
│       └── notification/        LoggingMailAdapter (implements catalog out-port)
│
├── identity
│   ├── domain/
│   │   ├── model/               User, Role, RefreshToken          (pure)
│   │   └── service/             (hashing helpers stay in app; none needed here)
│   ├── application/
│   │   ├── port/in/             AuthService (register/login/refresh/logout)
│   │   ├── port/out/            UserRepository, RefreshTokenRepository,
│   │   │                        TokenIssuer (JWT), PasswordHasher, CredentialsVerifier
│   │   ├── service/             AuthServiceImpl, RefreshTokenService (impl)
│   │   └── dto/                 RegisterRequest, LoginRequest, TokenRefreshRequest, AuthResponse
│   └── infrastructure/
│       ├── adapter/in/web/      AuthController
│       ├── adapter/out/persistence/  UserEntity, RefreshTokenEntity, Spring Data repos, mappers
│       ├── adapter/out/security/     JwtTokenIssuer (jjwt), BCryptPasswordHasher,
│       │                             SpringCredentialsVerifier (AuthenticationManager),
│       │                             JwtAuthenticationFilter, UserPrincipal, UserDetailsService impl
│       └── config/              SecurityConfig
│
├── catalog
│   ├── domain/
│   │   ├── model/               Deck (aggregate root), Card
│   ├── application/
│   │   ├── port/in/             DeckService, CardService, DeckAccessPort (published to study/review)
│   │   ├── port/out/            DeckRepository, CardRepository, LearnerSnapshotStore?,
│   │   │                        MailService (notify learners)
│   │   ├── service/             DeckServiceImpl, CardServiceImpl, DeckAccessServiceImpl
│   │   ├── event/               DeckDeletedEvent (record)
│   │   └── dto/                 deck/, card/ records
│   └── infrastructure/
│       ├── adapter/in/web/      DeckController, CardController, DeckDeletedListener (Spring events)
│       ├── adapter/out/persistence/  DeckEntity, CardEntity, Spring Data repos, mappers
│       └── config/
│
├── study
│   ├── domain/
│   │   ├── model/               CardProgress, StudyAttempt, StudyMode, WordState
│   ├── application/
│   │   ├── port/in/             StudyService
│   │   ├── port/out/            CardProgressStore, StudyAttemptStore, CardReader, DeckReader? (no — DeckAccessPort covers decks)
│   │   ├── service/             StudyServiceImpl
│   │   └── dto/                 study/ records
│   └── infrastructure/
│       ├── adapter/in/web/      StudyController
│       └── adapter/out/persistence/  CardProgressEntity, StudyAttemptEntity, Spring Data repos, mappers
│
└── review
    ├── domain/
    │   ├── model/               UserCardProgress, ReviewQuality, ReviewStatus, SrsSchedule (VO)
    │   └── service/             ReviewSchedulingPolicy, Sm2SchedulingPolicy (pure, no Spring)
    ├── application/
    │   ├── port/in/             ReviewService
    │   ├── port/out/            UserCardProgressStore, CardReader (shared with study? see §5)
    │   ├── service/             ReviewServiceImpl
    │   └── dto/                 review/ records
    └── infrastructure/
        ├── adapter/in/web/      ReviewController
        ├── adapter/out/persistence/  UserCardProgressEntity, Spring Data repo, mapper
        └── config/              SchedulingPolicyConfig (wires Sm2SchedulingPolicy bean)
```

## 3. Layer responsibilities & dependency rules (enforced)

| Layer | May depend on | Must never contain |
|---|---|---|
| `domain` | nothing (JDK only) | Spring, JPA/Hibernate/jakarta.persistence, servlet, Lombok is allowed (compile-only) |
| `application` | own domain, own ports, other contexts' `application/port/*` | HTTP (controllers), SQL/JPA entities, security filter code |
| `infrastructure` | application, domain | business rules |

- **Inbound ports** (`port/in`) = use-case interfaces; controllers call only these.
- **Outbound ports** (`port/out`) = interfaces owned by the needing context; implemented by infrastructure adapters.
- **Domain events**: `DeckDeletedEvent` published via Spring `ApplicationEventPublisher` from `DeckServiceImpl` (application layer — Spring events are an allowed messaging mechanism, not business logic), consumed by catalog infrastructure listener AFTER_COMMIT, which calls the `MailService` out-port. Same phases/semantics as today.
- Documented deviations from the template (deliberate, see analysis §7): repository ports sit in `application/port/out` (not `domain/repository`) because paging returns Spring Data `Page` — the wire format depends on it; domain stays framework-free either way.

## 4. Domain model highlights (moved, not rewritten)

- `Deck.isViewableBy(Long userId)` / `isOwnedBy(...)` — visibility/ownership rules move from `DeckServiceImpl.getViewable/getOwned` into the aggregate (same boolean logic, same 404-hiding and 403 semantics at the use-case layer).
- `CardProgress` state machine, `RefreshToken` lifecycle, `UserCardProgress.applySchedule`, `ReviewQuality.fromScore` — unchanged, now framework-free.
- `Sm2SchedulingPolicy` — math untouched; loses `@Component` (wired via config class in review infrastructure); pure input→output.
- Value objects: `SrsSchedule` record; enums as-is. No synthetic VOs (ids stay `Long`) — constraint: no over-engineering.

## 5. Cross-context seams (as built)

| Need | Port | Owner | Adapter |
|---|---|---|---|
| study/review need "deck visible to user X?" + load deck with cards | `catalog.application.port.in.DeckAccessPort.loadViewableDeck(deckId, userId)` → `DeckView` record (404 semantics for hidden decks) | catalog application | `DeckAccessServiceImpl` (transactional, same lazy-fetch-inside-tx behavior) |
| study/review read card snapshots (term/definition/hint) | each context's own out-port (`StudyCardReader`, `ReviewCardReader`) — deliberately duplicated so contexts stay decoupled | study / review application | `shared.infrastructure.persistence.CardRecordEntity` + `JpaCardRecordRepository`: a read-only (`insertable=false, updatable=false`) mapping of the catalog-owned `cards` table; each context's adapter maps rows to its own `StudyCard`/`ReviewCard` records. Catalog's write model (`CardEntity`) untouched |
| deck-deletion learner snapshot (reads study/review tables) | `DeckServiceImpl` calls two narrow catalog out-ports — `StudyParticipantReader`, `ReviewParticipantReader` — returning shared `DeckLearner` records | catalog application | study + review persistence adapters (in-tx, before the delete; rows are gone at commit) |
| deck-deletion mail | `shared.application.port.out.MailService` | shared kernel | `LoggingMailAdapter` (dev; prod SMTP impl swaps in) |

## 6. Security (behavior-frozen)

- `SecurityConfig` unchanged in *effect*: same matchers, same order (`/api/decks/*/study/**` and `GET /api/decks/me` before public `GET /api/decks/**`), same permitAll/authenticated split, CORS permissive dev config.
- `JwtAuthenticationFilter` same logic; principal becomes `UserPrincipal` (implements `UserDetails`, wraps `identity.domain.model.User`). `@AuthenticationPrincipal UserPrincipal` in controllers; use cases receive `Long userId` / domain `User` as today.
- Login: `SpringCredentialsVerifier` wraps `AuthenticationManager`; uniform `BadCredentialsException` message preserved.
- `RefreshTokenRepository.revokeAllForUser` keeps `REQUIRES_NEW` on the adapter method.

## 7. Migration order (each step compiles + `./gradlew test` green)

1. `shared` kernel (exceptions, web error handler, async config) — mechanical import updates everywhere.
2. `identity` (biggest: security chain + persistence split + DTOs).
3. `catalog` (+ `DeckAccessPort`, event + mail port).
4. `study` (+ delete `learning/` after `WordState` extraction — decision D1).
5. `review` (SRS wiring).
6. Cleanup: remove empty old packages, final dependency check, docs.

## 8. Testing strategy

- Existing 38 unit tests keep passing (imports adjusted; Mockito mocks retarget ports).
- New domain unit tests: `CardProgress` state machine, `Sm2SchedulingPolicy` schedule matrix, `RefreshToken` lifecycle, `Deck` visibility, `ReviewQuality.fromScore` invalid input.
- New application tests where logic moved (use-case flow with mocked ports).
- Contract checks by inspection: response records unchanged, `GlobalExceptionHandler` unchanged, security rules unchanged.
