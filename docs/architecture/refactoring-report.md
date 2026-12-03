# Refactoring Report — Layered Monolith → DDD + Hexagonal

Final report for the 7-phase refactor. Companion docs: `architecture-analysis.md`
(before state), `architecture-overview.md` (target, as-built), `domain-model.md`,
`dependency-rules.md`, `development-guidelines.md`.

## 1. Outcome

| Phase | Deliverable | Status |
|---|---|---|
| 1 | `architecture-analysis.md` — current state, bounded contexts, 8 problems | Done |
| 2 | `architecture-overview.md` — target design | Done |
| 3 | Incremental migration: shared → identity → catalog+study+review → cleanup | Done |
| 4 | Clean-code pass (structure IS the pass — services rewritten against ports) | Done |
| 5 | Test verification: all 38 pre-existing tests pass + 52 new tests | Done (90/90) |
| 6 | Docs updated (`BACKEND.md` + 3 new architecture docs) | Done |
| 7 | This report | Done |

## 2. What changed

### Package-by-layer → package-by-context
```
Before: config/ controller/ service/ repository/ entity/ dto/ exception/ event/ srs/ security/ learning/
After:  identity/ catalog/ study/ review/ shared — each with domain/ application/ infrastructure/
```

### Domain layer extracted (problem 2 fixed)
Every context now has a pure `domain/model` (no Spring, JPA, or `jakarta` imports):
- identity: `User`, `RefreshToken` (immutable `revoke()`), `Role`
- catalog: `Deck` (`isViewableBy`/`isOwnedBy` moved in from the service), `Card`
- study: `CardProgress`, `StudyAttempt`, `StudyMode`, `WordState`
- review: `UserCardProgress`, `ReviewQuality`, `ReviewStatus`, `SrsSchedule`,
  plus pure strategy `Sm2SchedulingPolicy` (lost `@Component`, wired via
  `SchedulingPolicyConfig`)

JPA entities + mappers now live in `infrastructure/adapter/out/persistence` —
roughly a dozen entity classes doubled (decision **D2**).

### Ports & adapters (problems 1, 4, 6 fixed)
- In: `port/in` use-case interfaces (`AuthService`, `DeckService`, `CardService`,
  `StudyService`, `ReviewService`, `DeckAccessPort`). Controllers inject only these.
- Out: `port/out` persistence, security (`TokenIssuer`, `PasswordHasher`,
  `CredentialsVerifier`), notification (`MailService`), cross-context readers.
- Cross-context: study/review now go through catalog's `DeckAccessPort` (returning a
  `DeckView` record — no domain import) instead of injecting `DeckService` directly.
- Repositories behind ports (decision **D3** — ports in `application/port/out`,
  Spring Data `Page/Pageable` allowed there).

### Cross-context seams
- `DeckAccessPort.loadViewableDeck(deckId, userId)` → `DeckView(deckId, cards)` —
  the single "can user V see deck X" gate for study/review.
- Read-only `shared.infrastructure.persistence.CardRecordEntity` maps the catalog
  `cards` table (`insertable=false, updatable=false`) — study/review read card
  snapshots without touching catalog's write model.
- Deck-deletion learner snapshot: catalog's `StudyParticipantReader` /
  `ReviewParticipantReader` ports implemented by study/review persistence adapters
  (in-tx reads before the cascade; documented "partnership" coupling).
- Mail via `shared.application.port.out.MailService` + `LoggingMailAdapter`.

### Security (decision **D4**)
`UserDetails` moved off the domain `User` onto `UserPrincipal` (security-adapter
wrapper). Filter chain, matcher order, uniform 401, `REQUIRES_NEW` revocation —
all behavior-frozen; controllers unwrap `getUserId()` (null-safe on public GETs).

### Removed
- `learning/` package (decision **D1**, user-approved): `VocabularyCard`/`StudySet`/
  `LearningDemo` duplicated the live state machine with no production callers.
  `WordState` survives as the study domain enum; `CardProgress` carries the rules.
- Legacy packages `controller/ service/ repository/ entity/ dto/ event/ srs/ config/`.

## 3. What did NOT change (behavior freeze verified)

- **API**: same endpoints, JSON shapes, status codes (spot-verified e2e: register,
  login, save/enroll/due/submit/remove reviews, MCQ answer, progress, 403/404 paths).
- **DB**: zero schema changes — Flyway V1–V8 untouched; boot with `ddl-auto=validate`
  passed against the live database.
- **Security**: matcher order (study → /me → public decks → anyRequest), CORS, JWT
  chain, refresh rotation + reuse detection with `REQUIRES_NEW` family revocation.
- **Transactions**: boundaries per method unchanged; event in-tx publish +
  AFTER_COMMIT async mail unchanged; dev-mail log format identical.
- **SM-2 math**: constants pinned by new `Sm2SchedulingPolicyTest` (14-case matrix).

## 4. Issues found & fixed during migration

| Issue | Fix |
|---|---|
| Anon requests on public `GET /api/decks/{id}` and `GET /api/decks/{id}/cards` NPE'd on `currentUser.getUserId()` (old code passed the nullable principal down) | Controllers unwrap null-safely on public GETs; caught by boot smoke test |
| Duplicate `AccessDeniedException` import aborted the Lombok annotation round → cascading "cannot find symbol" everywhere | Removed Spring's import; the handler maps both exception types by FQN |
| `CardRefRepository`/`DeckRefRepository` extended `CrudRepository` — no `getReferenceById` | Switched to `JpaRepository` |
| `DeckMapper.setIsPublic` — Lombok generates `setPublic()` for field `isPublic` | Renamed call (known gotcha, added to guidelines) |
| Stray empty `dto/src/...` directory tree left by a sed mishap | Removed |

## 5. Test coverage (90 tests, no Spring context)

| Suite | Count | Focus |
|---|---|---|
| `AuthServiceImplTest` | 8 | register/login/refresh/logout, uniform 401, no tokens on failure |
| `RefreshTokenServiceImplTest` | 10 | rotation, expiry, reuse → family revocation, hash-only storage |
| `DeckServiceImplTest` | 5 | owner guard, 3-table learner snapshot + dedup, event contract |
| `StudyServiceImplTest` | 15 | quiz gen, filters, grading, state machine, progress, star |
| `ReviewServiceImplTest` | 14 | due batching/clamp, save/enroll idempotency, SM-2 application, 404 guards |
| `CardProgressTest` | 9 | full MCQ state machine incl. demote/re-master |
| `Sm2SchedulingPolicyTest` | 14 | SM-2 matrix: all qualities, ease/interval caps, mastery threshold |
| `RefreshTokenTest` | 5 | lifecycle, expiry boundary, revoke immutability |
| `DeckTest` | 7 | visibility/ownership matrix, unmodifiable cards |
| `ReviewQualityTest` | 3 | score mapping + invalid scores |

## 6. Known trade-offs / follow-ups

- **Partnership coupling** (catalog ports ↔ study/review adapters) is deliberate —
  it is what keeps the deck-deletion snapshot in-transaction. An event-outbox would
  decouple fully but is over-engineering today.
- **`Page`/`Pageable` in out-ports** (D3) — fine until pagination needs change; a
  custom slice would be the trigger to revisit.
- **No Testcontainers/@SpringBootTest yet** — repository adapters and the security
  chain are covered only by the boot smoke test. Natural next step (roadmap §13.4).
- **Anonymous principal handling** relies on a convention (null-safe unwrap on
  public GETs). An argument resolver returning `Optional<Long>` would harden it.

## 7. Compliance with constraints

| Constraint | Met |
|---|---|
| Business rules preserved (bit-for-bit SM-2, MCQ thresholds, token lifecycle) | Yes — pinned by tests |
| API endpoints/JSON/status codes unchanged | Yes — e2e spot-verified |
| DB schema untouched (Flyway V1–V8) | Yes — `validate` passed |
| Transaction boundaries + `REQUIRES_NEW` semantics | Yes |
| Security behavior (matcher order, 401/403/404 semantics) | Yes |
| Exceptions map identically (incl. uniform 401, both AccessDenied types) | Yes |
| No silent behavior change (all decisions documented: D1–D4) | Yes |
| No over-engineering (Long ids, Spring `Page`, no event outbox) | Yes |
