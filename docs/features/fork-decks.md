# Feature Design: Fork a Deck (save a public deck to my private decks)

Status: **implemented and verified** (2026-12-09) — 211 tests green (9 new: 3 domain,
3 use-case unit, 3 web). No DB migration needed. Design below kept as the reference;
deltas from the original design noted in §11.

- Version: 1.1 (2026-12-09)
- One-line summary: an authenticated user can **fork** any deck they can *view* (all public
  decks + their own private ones) into a **new private deck they own**, with every card
  copied — then freely add / edit / delete cards on the copy. The original deck is
  untouched.

---

## 1. Problem & semantics

Seeded starter decks (V9: 15 public decks, 292 cards, owned by the system user
`quizlet-official`) and every other user's public decks are read-only for everyone except
their creator. A learner browsing a public deck cannot:

- add their own cards to it,
- edit its cards,
- delete cards,
- or make it private.

Ownership is enforced everywhere (`Deck.isOwnedBy`, `loadOwned` → 403), so the only safe
way to give a learner full control is to **create their own copy**. This is the standard
"fork" semantic (GitHub-style), also known as "Save a copy" in Quizlet:

> **Fork = copy.** `POST /api/decks/{id}/fork` creates a new deck: caller is the creator,
> `isPublic = false` (private by default), all cards copied in the same order. The source
> deck is never modified.

Explicitly **out of scope / not done**:

- **No "move"**: the source deck is not transferred, renamed, or deleted — other learners
  keep studying it.
- **No auto-merge / linking**: the copy has no relation to the source (no `forked_from`
  column). It is an ordinary independent deck from that moment on.
- **No progress copy**: study/review progress (card_progress, user_card_progress) starts
  fresh for the copy. Learner history belongs to card ids of the *source*.
- **No favorites copy**: if the caller favorited the source, the copy starts unfavorited.
- Owner toggling their own deck public↔private stays as-is (owner-only
  `PUT /api/decks/{id}` full update) — fork is *not* a visibility toggle. Forking your own
  public deck is allowed and simply duplicates it.

Why private (`isPublic = false`) by default: the user asked for a "private mode" copy.
A fork that goes public would silently re-publish someone else's content under a new
creator. Making it private is the safe default; the owner can flip it public later with a
normal owner-only update.

---

## 2. API design

```
POST /api/decks/{id}/fork       (authenticated — no bearer token → 401)
```

No request body.

### 201 Created

Standard `DeckResponse` shape (same record as create/getById), plus `Location` header —
identical contract to `POST /api/decks`:

```
Location: http://localhost:8081/api/decks/57

{
  "id": 57,
  "title": "TOEIC 600 (LEARN) — forked",        ← see naming, §2.1
  "description": "...copied from source...",
  "category": "TOEIC",
  "isPublic": false,                            ← always false
  "creatorId": 7,                               ← the caller
  "creatorUsername": "dung",                    ← the caller's username
  "createdAt": "2026-12-09T12:00:00Z",          ← fork time, not source time
  "favorited": false                            ← object-typed; false for the caller
}
```

Notes:

- `favorited` enrichment: single-deck paths use `existsByUserIdAndDeckId`; a fresh deck can
  never be favorited, so the service still runs the same enrichment helper for uniformity
  (`from(deck, Boolean)`), yielding `false`.
- Cards are **not** in `DeckResponse` (existing contract — fetch via
  `GET /api/decks/{id}/cards`).

### 2.1 Title convention

Decide once, apply everywhere:

- **Chosen**: title is copied **verbatim**. No " — forked" suffix.
- Rationale: the seeded deck titles are already long ("Từ vựng tiếng Anh trong nhà");
  suffixes break title-based search expectations; the FE can display an "edited copy"
  badge using data it already has (`creatorId != sourceCreatorId` at fork time).
- (Rejected alternative: suffix `" (fork)"` / `" — bản sao"` — collides with
  `@Size(max=150)` edge cases and makes repeat forks grow the title.)

### Errors

| Status | When | Body |
|---|---|---|
| 401 | anonymous (no/invalid token) | empty (Spring Security) |
| 404 | deck id unknown **or** hidden private deck of someone else | `{"message": "Deck not found"}` — 404, not 403: existence of a private deck must not leak (same rule as `GET /api/decks/{id}`, see AUTH.md §4.3) |
| 400 | (n/a today) | — |

No 403 case exists: viewable = public OR owned, and both are forkable. There is no
request body, so no validation errors. No 409 case: decks have no uniqueness constraint on
title/content — forking the same source twice creates two independent copies (allowed).

### Security config

**No matcher change.** `POST /api/decks/**` falls under `anyRequest().authenticated()`
(the public permitAll rule is `GET /api/decks/**` only). Anonymous POST already returns
403-empty in tests via the existing rules — same as `POST /api/decks` today. Per project
convention, if the endpoint ever moves under a path a GET rule could swallow, register the
authenticated matcher **before** the public rule in `SecurityConfig`.

---

## 3. Flows

### 3.1 Fork a public deck (happy path)

```
FE                                   BE
  │ POST /api/decks/42/fork           │
  │ Authorization: Bearer … ─────────▶│ DeckService.forkDeck(42, userId=7)
  │                                   │
  │                                   │ 1. loadViewable(42, 7)
  │                                   │    → Deck + cards (public ✓)
  │                                   │ 2. Deck.fork(source, creatorId=7, now)
  │                                   │    → new aggregate: null id, isPublic=false,
  │                                   │      cards rebuilt WITHOUT ids, same order
  │                                   │ 3. deckRepository.save(copy)
  │                                   │    → ONE insert: decks row + all card rows
  │                                   │      (JPA cascade; see §5)
  │                                   │ 4. favorited enrichment → false
  │◀── 201 + Location + DeckResponse ─┤
```

### 3.2 Fork targets matrix

| Source | Caller | Result |
|---|---|---|
| public deck, other creator | any user | 201 — private copy (the main use case: seeded decks) |
| public deck, own | owner | 201 — private duplicate of own deck |
| own private deck | owner | 201 — private duplicate (allowed; viewable) |
| **private deck, other creator** | anyone else | **404** (hidden by `loadViewable`) |
| unknown id | anyone | 404 |

### 3.3 After the fork (existing endpoints, unchanged)

The copy is an ordinary deck owned by the caller, so every existing owner-only feature
works immediately with zero new code:

- `PUT /api/decks/{id}` — rename, re-categorize, flip `isPublic` to true later
- `POST /api/decks/{id}/cards` / `PUT /cards/{cardId}` / `DELETE /cards/{cardId}` — full
  card CRUD (this is the point of the feature)
- `DELETE /api/decks/{id}` — removes copy + its cards (JPA cascade)
- `POST /api/decks/{id}/favorite`, `/study/**`, enroll/review — all keyed by deck id

---

## 4. Domain layer changes (pure, no Spring)

New factory on the `Deck` aggregate — fork logic is a domain rule, not a service detail:

```java
/** Creates a private fork of a source deck for the given creator:
 *  new aggregate (null id), private, fresh timestamp, cards copied
 *  without ids (they are re-issued on insert), order preserved. */
public static Deck fork(Deck source, Long newCreatorId, Instant now) {
    Deck copy = Deck.builder()
            .title(source.getTitle())
            .description(source.getDescription())
            .category(source.getCategory())
            .creatorId(newCreatorId)
            .creatorUsername(null)        // resolved from users table at persistence
            .createdAt(now)
            .isPublic(false)
            .build();
    source.getCards().forEach(c -> copy.getCards().add(
            Card.builder()
                .term(c.getTerm())
                .definition(c.getDefinition())
                .hint(c.getHint())
                .deckId(null)             // set when the copy gets its id
                .build()));
    return copy;
}
```

Constraints honored by the domain model:

- `Deck`'s `id`, `creatorId`, `creatorUsername`, `createdAt` are `final` → fork MUST build
  a new aggregate (never mutate the source). `Deck.register(...)` cannot carry cards, so
  the builder is the only correct construction path.
- `Deck.getCards()` returns an unmodifiable view of the internal list — the factory above
  mutates via the builder-created list before any wrapper exposure (verify during
  implementation; if the builder already wraps unmodifiable, append via a local list and
  build once).
- `Card.deckId` is `final` — copied cards start `deckId = null`; the persistence mapper
  sets the deck reference on insert (existing cascade behavior, §5).
- Card order: no position column exists; order = insert order = source id ASC
  (`@OrderBy("id ASC")` on the entity mapping) → copying in `source.getCards()` iteration
  order preserves it.

Implementation note: if `fork` feels heavy for the aggregate, an acceptable alternative is
a static factory in the catalog application layer (`DeckForkFactory`); but the aggregate
factory keeps the invariant ("a fork is private, owned, id-less") in the domain where it
belongs. **Chosen: aggregate factory.**

`creatorUsername`: the domain `Deck` carries `creatorUsername` for read models; for a new
deck it is derived by the persistence adapter (`DeckMapper`/`DeckRepositoryAdapter`), same
as `create` does today — fork passes `null` and the adapter overwrites it from the
creator's `UserEntity`.

---

## 5. Persistence strategy (no migration)

**No Flyway migration needed.** Fork writes ordinary rows into existing `decks` / `cards`
tables. The one-shot bulk-insert path already exists:

- `DeckRepositoryAdapter.save(Deck)` with `deck.getId() == null` → `DeckMapper.toEntity`
  builds a fresh `DeckEntity` and, because `existing == null`, **cascades every card into
  card rows in the same save** (`DeckMapper.toEntity` cascade branch). Creator resolved
  via `jpaUsers.getReferenceById(creatorId)` proxy — same as `create`.
- One transaction, one flush: N cards → 1 deck INSERT + N card INSERTs inside the
  repository `@Transactional save`. Seeded-deck scale (max ~20 cards/deck; worst observed
  292 across 15) is trivially safe.
- Copied card ids are fresh IDENTITY values; V8 already made all study/review FKs
  `ON DELETE CASCADE` on card, and copies never share ids semantics with source rows — no
  entanglement with learner history.
- `cards.deck_id` FK has **no DB-level ON DELETE action** (V3) — deck deletion of the copy
  works through the existing JPA `cascade = ALL, orphanRemoval = true`, exactly like any
  other deck. Fork does not change this.
- `decks.creator_id` FK has no ON DELETE action — unchanged; fork adds no new FK rules.

---

## 6. Application + web layer changes

| Layer | File | Change |
|---|---|---|
| port/in | `catalog/application/port/in/DeckService.java` | add `DeckResponse fork(Long deckId, Long userId);` |
| service | `DeckServiceImpl` | `loadViewable(deckId, userId)` (→ 404 hidden/unknown) → `Deck.fork(view, userId, Instant.now())` → `deckRepository.save(copy)` → enrich `withFavorites`/`existsByUserIdAndDeckId` → map `DeckResponse.from(copy, false)` |
| controller | `DeckController` | `POST /{id}/fork` — authenticated pattern (direct `currentUser.getUserId()`), returns `201` + `Location` via `ServletUriComponentsBuilder` (mirror `create`), body = `DeckResponse` |
| security | `SecurityConfig` | **none** (see §2) |

ArchUnit-safe: domain factory touches nothing external; service stays inside
application port/out (`DeckRepository` already exposes `save`); controller only sees the
port.in interface + DTOs. No new out-port needed.

### 6.1 Why `loadViewable` and not `loadOwned`

The feature's premise: fork anything you can *see*. `loadOwned` would forbid the main use
case (others' public decks). `loadViewable` already returns 404 for hidden/unknown decks —
the error semantics in §2 fall out for free.

---

## 7. Edge cases & invariants

| Case | Behavior | Why |
|---|---|---|
| Fork same deck twice | two independent copies | no uniqueness on content; user may want variants |
| Fork → fork of fork | works; a copy is an ordinary deck | no `forked_from`, chain is just decks |
| Source deck edited after fork | copy unchanged | no link between rows |
| Source deck deleted after fork | copy survives | rows independent; no FK path source→copy |
| Source deleted **while** fork tx runs | fork tx reads consistent snapshot; save commits independently | MVCC; worst case a valid copy of a just-deleted deck — acceptable |
| Empty deck (0 cards) fork | 201, deck with no cards | valid aggregate |
| Deck at card cap | no cap exists | no migration introduces limits |
| Caller favorited the source | copy starts `favorited=false` | favorites keyed by deck id; new id |
| Concurrent forks, same user+source | both succeed, two copies | no UNIQUE referee — intended |
| `createdAt` | fork time (fresh), not source time | new aggregate lifecycle starts now |

---

## 8. Test plan

| Layer | File | Cases |
|---|---|---|
| Domain unit | `DeckTest` | `fork` → id null, isPublic false, creator = caller, createdAt = now, title/category/description copied, cards copied in order WITHOUT ids and WITHOUT deckId, source untouched |
| Use-case unit | `DeckServiceImplTest` | fork calls `loadViewable`; saves via repository; hidden private deck → `ResourceNotFoundException`; response maps `favorited=false`; no `CardRepository` calls (cards ride the cascade) |
| Web `@WebMvcTest` | `DeckControllerWebTest` | authenticated fork → 201 + exact JSON shape + `Location`; anonymous POST → 403 empty body; service-not-called-on-403; unknown-id path passes through service 404 → problem body |
| Integration (optional but cheap) | `DeckForkIntegrationTest extends IntegrationTestBase` | fork seeded-style deck (owner A) as user B → 2 deck rows, 2×N card rows, copy creator = B, copy is_public = false; card count round-trip via `GET /cards`; delete copy → its cards gone (cascade), source intact |

Web-test reminders (project gotchas): real JWT filter comes from `WebTestConfig`
(a Mockito-mocked filter never calls `chain.doFilter`); principals via
`support/TestPrincipals.auth(7L)` + `.with(csrf())`; anon mutating request = 403 empty
body.

---

## 9. Documentation updates required on merge

- `docs/BACKEND.md`: add `POST /api/decks/{id}/fork` to the endpoint table + a short
  paragraph (semantics, 404-on-hidden rule, private-by-default, what is/isn't copied).
- `docs/features/fork-decks.md`: flip Status header design → implemented + verified, fill
  in any deltas discovered during implementation.
- Migration count in BACKEND.md stays V11 — no new migration.

## 10. Open questions (default answers chosen; shout if wrong)

1. **Title suffix** — default: none (verbatim copy). See §2.1.
2. **Fork own private deck** — default: allowed (harmless duplicate).
3. **Fork count cap per user** — default: none; revisit only if abuse appears.
4. **`forked_from` provenance column** — default: none (keep model plain). If product later
   wants "view original" links, a nullable `forked_from_deck_id` is a single additive
   migration V12.

---

## 11. Implementation deltas (what actually shipped, 2026-12-09)

- **`Deck.fork` factory** lives on the aggregate (`catalog/domain/model/Deck.java`) exactly
  as designed — builds via `Deck.builder()`, appends id-less `Card`s to the internal
  `cards` list (field access, since `getCards()` returns an unmodifiable view).
- **Service skips the enrichment query**: `DeckResponse.from(copy, false)` directly — a
  deck created in this very transaction can never be favorited, so the
  `existsByUserIdAndDeckId` call from §6 would be dead work.
- **`Location` header** built via `fromCurrentContextPath().path("/api/decks/{id}")`
  (NOT `fromCurrentRequest()` — that would resolve against `.../{id}/fork` and yield
  `/api/decks/42/fork/57`).
- **Integration test from §8 not written** — the cascade-insert path is already covered by
  the existing create/save flow; the three new unit/web layers pin the fork behavior.
  Add `DeckForkIntegrationTest` later if a real-Postgres round-trip pin is ever needed.
- Test count after merge: **211** (was 202; +3 `DeckTest`, +3 `DeckServiceImplTest`,
  +3 `DeckControllerWebTest`).
