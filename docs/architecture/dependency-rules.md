# Dependency Rules — quizlet-fake

Rules enforced by package structure. Violations = compile-time smell; review them in PRs
(the build does not fail on them — consider ArchUnit if the codebase grows).

## 1. Layer rules (inside every context)

| Layer | May depend on | Must never contain |
|---|---|---|
| `domain/` | JDK only (Lombok allowed — compile-time only) | Spring, JPA/Hibernate, `jakarta.*`, servlet API, business triggers for infrastructure |
| `application/` | own `domain/`, own `port/`, other contexts' `application/port/*`, `shared/` | controllers, JPA entities, Spring Security filter code, JPQL |
| `infrastructure/` | own `application/`, own `domain/`, `shared/`, Spring | business rules (adapters only translate) |

Direction is one-way: `infrastructure → application → domain`. Nothing points back inward.

## 2. Port placement

- **`application/port/in`** — use-case interfaces (`AuthService`, `DeckService`, `StudyService`, `ReviewService`, `DeckAccessPort`). Controllers inject only these.
- **`application/port/out`** — infrastructure contracts the application owns: persistence (`UserRepository`, `DeckRepository`, `CardProgressStore`, `UserCardProgressStore`, …), security (`TokenIssuer`, `PasswordHasher`, `CredentialsVerifier`), notification (`MailService`), cross-context readers.
- Each port has exactly one adapter; each adapter implements exactly one context's port.

Documented deviation (decision D3): repository ports live in `application/port/out`
rather than `domain/repository` because paging returns Spring Data `Page` — the wire
format of `searchPublic`/`getMyDecks` depends on it. Domain classes stay framework-free.

## 3. Cross-context rules

```
study   ──▶ catalog.application.port.in.DeckAccessPort
review  ─▶ catalog.application.port.in.DeckAccessPort
catalog ──▶ shared.application.port.out.MailService        (via event listener)
study   ──▶ shared.infrastructure.persistence (read-only cards view)
review  ──▶ shared.infrastructure.persistence (read-only cards view)
all     ──▶ shared.domain.exception, shared.application.port.out.DeckLearner
```

- **No domain-to-domain imports.** Contexts exchange data as value records
  (`DeckView`, `DeckLearner`, `StudyCard`, `ReviewCard`) or via ports.
- **No cross-context persistence**: each context's Spring Data repositories only touch
  its own tables. Study/review read card columns through the shared read-only
  `CardRecordEntity` — never through catalog's `CardEntity`.
- **Partnership ports** (documented coupling, deliberate): catalog's
  `StudyParticipantReader`/`ReviewParticipantReader` are implemented by study/review
  persistence adapters. This is the in-tx learner snapshot for deck deletion — the
  reads MUST run before commit because the rows are cascade-deleted at commit.
- **Events**: `DeckDeletedEvent` (record, catalog `application/event`) is published
  in-transaction by `DeckServiceImpl` and consumed AFTER_COMMIT by catalog's
  infrastructure listener. Spring `ApplicationEventPublisher` is an allowed
  application-layer mechanism, not a domain concept.

## 4. Domain purity checklist (new code)

- [ ] No `org.springframework`, `jakarta`, `javax` imports under any `domain/` package
- [ ] Time comes in as a parameter (`Instant now`) — no `Instant.now()` in domain services
- [ ] Mutable aggregates expose behavior methods (`recordCorrect`, `applySchedule`,
      `updateDetails`), not bare setters (review's `UserCardProgress` is the one
      deliberate exception — documented dumb state holder)
- [ ] Factories for construction rules (`User.register`, `Deck.register`,
      `UserCardProgress.enroll`, `StudyAttempt.record`, `CardProgress.start`)
- [ ] Immutable results where callers persist explicitly (`RefreshToken.revoke`,
      `SrsSchedule`)
