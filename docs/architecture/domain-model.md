# Domain Model — quizlet-fake

Aggregates, invariants, and state machines per bounded context. Domain classes are pure
(unit-testable without Spring); persistence adapters map them to JPA entities.

## identity

### `User` (aggregate root) — table `users`
- Fields: `id, username, email, password (BCrypt hash), role, createdAt`
- Factory: `User.register(username, email, passwordHash)` — stamps `createdAt`, role `ROLE_USER`
- `authority()` → role name; the security adapter wraps this in `UserPrincipal`
- Invariant: password is **never** the raw value; uniform login error prevents
  username/email enumeration (enforced at the use-case layer)

### `RefreshToken` — table `refresh_tokens`
- Fields: `id, user, tokenHash (SHA-256 hex), expiresAt, revokedAt (NULL = live), createdAt`
- Raw token exists only in the login/refresh response; storage = hash only
- Lifecycle:

```
issue ──▶ ACTIVE ──rotate/logout──▶ REVOKED (revokedAt set, immutable new instance)
             │
             └── past expiresAt ──▶ EXPIRED (isExpired, state row unchanged)
```

- `revoke(now)` returns a **new** instance — persistence re-saves it explicitly
- Reuse of a revoked token = theft signal → use-case revokes the whole family
  (`REQUIRES_NEW`), then rejects

## catalog

### `Deck` (aggregate root, owns `Card`) — tables `decks`, `cards`
- Fields: `id, title, description, category, creatorId, creatorUsername, createdAt, isPublic, cards`
- Creator referenced by **id + username** (no identity-context import)
- Visibility & ownership (the security-relevant core):

```
isViewableBy(userId) = isPublic || isOwnedBy(userId)
isOwnedBy(userId)    = userId != null && userId.equals(creatorId)
```

- Private decks hidden from strangers read as **404**, not 403 (existence hiding);
  modification by non-owner = 403
- `updateDetails(...)` — full update; creator/createdAt immutable
- `getCards()` unmodifiable view (insertion order = id ASC as loaded)
- Deck lifecycle drives card lifecycle (JPA cascade ALL + orphanRemoval; DB also has
  ON DELETE CASCADE so raw-SQL deletes stay consistent)

### `Card`
- Fields: `id, deckId, term, definition, hint`
- `updateDetails(term, definition, hint)`

## study (MCQ learning)

### `CardProgress` (aggregate) — table `card_progress`, unique (user_id, card_id)
- Fields: `id, userId, cardId, state, consecutiveCorrect, starred, updatedAt`
- Missing row = implicitly `NOT_LEARNED` (lazy creation on first answer/star)
- State machine (`MASTERY_THRESHOLD = 2`):

```
NOT_LEARNED ──correct──▶ STILL_LEARNING ──correct (streak ≥ 2)──▶ MASTERED
     ▲                        ▲   │                                   │
     │      wrong: streak = 0 ┘   └────────── wrong: demote ────────────┘
     └───────────────── wrong (streak stays 0) ──────────────────────────
```

- `toggleStar()` independent of state (personal bookmark, works on public decks)

### `StudyAttempt` — table `study_attempts` (append-only history)
- Fields: `userId, cardId, deckId (denormalized), mode, correct, selectedCardId, answeredAt`
- Factory `StudyAttempt.record(...)` stamps `answeredAt`
- `StudyMode` enum: `MULTIPLE_CHOICE` (extend = widen the V5 CHECK constraint first)

## review (SRS)

### `UserCardProgress` (aggregate) — table `user_card_progress`, unique (user_id, card_id)
- Fields: `id, userId, cardId, intervalDays (0 = relearn in minutes), repetition,
  easeFactor (init 2.5), nextReviewDate, status, updatedAt`
- Deliberate mutable state holder: `applySchedule(SrsSchedule)` copies a computed
  schedule onto the row — HOW schedules are computed lives in the strategy below
- Factory `enroll(userId, cardId, now)` = NEW row due immediately (save/enroll flow)
- `ReviewStatus`: NEW → LEARNING (relearn cycle) → REVIEW (day-scale) → MASTERED (≥ 21d)

### `ReviewQuality` (enum, Anki-style 1–4)
`AGAIN(1) forgot · HARD(2) struggled · GOOD(3) recalled · EASY(4) instant` —
`fromScore` rejects anything else (controller validation is the first gate).

### `ReviewSchedulingPolicy` / `Sm2SchedulingPolicy` (strategy, pure domain service)
- Input: current progress + quality + `now`; Output: immutable `SrsSchedule` record
- SM-2 constants: ease 2.5 init, clamp [1.3, 2.8]; interval cap 365d; mastery ≥ 21d;
  relearn 10 min; HARD ×1.2 (ease −0.15); GOOD ×ease; EASY ×ease ×1.3 (ease +0.10);
  AGAIN = repetition 0, ease −0.20
- Wired as a bean by `review.infrastructure.config.SchedulingPolicyConfig` — swapping
  algorithms = new implementation + one bean change

## shared kernel

- `ResourceNotFoundException` (→ 404), `DuplicateResourceException` (→ 409),
  `InvalidCredentialsException` (→ 401, uniform message), `AccessDeniedException` (→ 403)
- `DeckLearner(userId, username, email)` — cross-context record for the deck-deletion
  learner snapshot
- `MailService.sendDeckDeletedNotice(recipient, deckTitle, ownerUsername)` — transport
  swapped per environment
