# Feature: Favorite Decks (backend DONE + tested)

Status: **implemented and verified on the backend** (202 tests green, migration applied to dev DB, app boots). This document is the contract for the Angular frontend. Nothing on existing endpoints changed shape except the additive `favorited` field described below.

## What the backend did

- New per-user bookmark relation (`deck_favorites` table, UNIQUE per user+deck, cascades on user/deck delete).
- Toggle endpoint, favorites list endpoint, and a nullable `favorited` field on every deck payload.
- Visibility rule: you may only favorite a deck you can view (public **or** your own). Someone else's private deck behaves as if it does not exist → **404**, not 403.

## New endpoints

Base: `http://localhost:8081` — all require `Authorization: Bearer <accessToken>` unless noted.

### 1. Toggle favorite — `POST /api/decks/{deckId}/favorite`

No request body. Flips the state and returns the state **after** the toggle (idempotent-safe; double-click just toggles twice back to the original state).

```json
// 200 OK
{ "deckId": 42, "favorited": true }
```

Errors:

| Status | When |
|---|---|
| 403 | no/invalid bearer token |
| 404 | deck does not exist OR is another user's private deck |

### 2. My favorites — `GET /api/decks/favorites`

Authenticated only. Returns the standard Spring `Page` JSON, **most recently favorited first**. Default page size 20.

```json
// 200 OK
{
  "content": [
    {
      "id": 1, "title": "IELTS Vocab", "description": "...", "category": "IELTS",
      "isPublic": true, "creatorId": 7, "creatorUsername": "alice",
      "createdAt": "2025-01-01T00:00:00Z",
      "favorited": true
    }
  ],
  "totalElements": 1,
  ...
}
```

Errors: 403 anonymous (this literal path is matched **before** the public `GET /api/decks/**` rule — `GET /api/decks/favorites` is never treated as `GET /api/decks/{id}`).

## Additive change on existing payloads

`DeckResponse` gained a **nullable** `favorited` field (last position):

| Caller | `favorited` |
|---|---|
| Authenticated (valid bearer token) | `true`/`false` — set on `GET /api/decks/search`, `GET /api/decks/me`, `GET /api/decks/{id}`, `GET /api/decks/favorites` |
| Anonymous | **field omitted** (Jackson `non_null`) — do not rely on it being `false`; check presence or just gate on auth state |

Toggle vs. heart UI: prefer driving the heart state from `favorited` on the deck object, and apply the toggle response (`{deckId, favorited}`) to local state immediately after the POST succeeds.

## FE work checklist

1. Heart icon on deck cards + deck detail: render from `favorited` (when present).
2. Click → `POST /api/decks/{id}/favorite` with bearer token → set heart from response.
3. Third deck mode tab "Favorites" → `GET /api/decks/favorites`, paged like My decks.
4. Anonymous users: hide/disable the heart (no `favorited` field, toggle would 403).
5. 404 on toggle (deck un-published/deleted while viewing) → remove deck from local list.
