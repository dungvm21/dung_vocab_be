---
name: arch-rules
description: Hexagonal/DDD boundary rules for this codebase — what may import what, cross-context access patterns, where code goes. Use when placing new code, wiring cross-context features, or fixing ArchUnit violations.
---

# Architecture Rules (DDD + Hexagonal)

4 bounded contexts + shared kernel, package-per-context:
`identity` (auth/tokens) · `catalog` (decks/cards) · `study` (MCQ learning) · `review` (SRS) · `shared`

## Per-context layout

```
<context>/
├── domain/            # PURE. No Spring/JPA/jakarta/javax. Lombok OK. State machines + rules
├── application/
│   ├── port/in/       # use-case interfaces (controllers depend on these)
│   ├── port/out/      # infra contracts (repos, mail, security, other contexts)
│   ├── service/       # @Service orchestrators — ports only
│   ├── dto/           # request/response records
│   └── event/         # application events (catalog: DeckDeletedEvent publisher)
└── infrastructure/
    └── adapter/
        ├── in/web/    # @RestController
        ├── in/event/  # @TransactionalEventListener consumers
        └── out/
            ├── persistence/   # JPA entities + mappers + repository adapters
            └── security/      # identity only: JwtService, UserPrincipal, AppUserDetailsService
```

## Dependency direction (ArchUnit-enforced, `architecture.ArchitectureTest`)

- `domain` → NOTHING (no spring, no hibernate, no jakarta/javax)
- `application` → domain + its own port.in/out + shared application ports. NEVER `infrastructure`
- `infrastructure.adapter.in.web` → application port.in + dto only (no adapter.out.persistence, no application.service internals)
- Cross-context → ONLY via `application.port` + value records/DTOs. Never entities, never repos of another context

## Cross-context patterns (existing precedents)

- **Pull data**: `study`/`review` → catalog via `DeckAccessPort.loadViewableDeck` → returns `DeckView` record. Copy this shape for any new cross-context read.
- **Partnership**: deck-deletion needs learner lists from study/review tables → catalog defines reader ports (`StudyParticipantReader`, `ReviewParticipantReader`); the other contexts' persistence adapters implement them; calls run in-tx inside the publisher's transaction. Use for "I need your data at my transaction time".
- **Read-only shared mapping**: `shared.infrastructure.persistence` has `CardRecordEntity` + `JpaCardRecordRepository` mapping the `cards` table with `insertable=false, updatable=false` columns — for study/review card readers. Don't create second mappings of a table per context without this pattern.
- **Documented carve-outs** (allowed exceptions, see `dependency-rules.md`): identity persistence FK-join, `UserPrincipal` usage in web adapters.

## Events

- Publish via `ApplicationEventPublisher` INSIDE the transaction (catalog `DeckDeletedEvent` precedent).
- Consume with `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async` in `infrastructure/adapter/in/event/`. Listener must never roll back the publisher's tx.

## Where does X go?

| Thing | Location |
|---|---|
| Business rule / state transition | `domain/model` |
| Orchestration, tx boundary | `application/service` |
| New external call (mail, AI, SMTP) | `application/port/out` interface + `infrastructure/adapter/out/<tech>` impl |
| Security token logic | identity only (`adapter/out/security`) |
| Cross-cutting config beans | `<context>/infrastructure/config/` or `shared/infrastructure/config/` |

Design docs: `docs/architecture/` (overview, domain-model, dependency-rules, refactoring-report with decisions D1–D4). Read `dependency-rules.md` before arguing with ArchUnit.
