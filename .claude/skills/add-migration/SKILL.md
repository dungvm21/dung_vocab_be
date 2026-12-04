---
name: add-migration
description: Add a Flyway DB migration safely in this project (naming, ON DELETE CASCADE rule for FKs to cards/decks, validate mode, docs). Use when changing schema, adding tables/columns/constraints/indexes, or fixing FK behavior.
---

# Add Flyway Migration

## Hard rules

- **Never edit an applied migration.** Files in `src/main/resources/db/migration/` V1–V9 are applied. Always add a new `V<n>__descriptive_snake_case.sql` with the next number.
- `spring.jpa.hibernate.ddl-auto=validate` — Flyway owns the schema. Never create/alter tables via JPA annotations; entities must match migrations exactly or boot fails on validate.
- Boot 3.3.4 BOM does not manage the flyway starter; deps are declared directly (`flyway-core` + `flyway-database-postgresql`). No change needed, just don't "fix" them to starters.

## Project-specific FK rule

Any new table/FK referencing `cards` or `decks` MUST use `ON DELETE CASCADE`. Deck/card deletion sweeps dependent rows at the DB level (V8 precedent, decision recorded in BACKEND.md gotcha #17). Services never hand-delete dependent rows.

```sql
ALTER TABLE my_new_table
    ADD CONSTRAINT fk_my_table_card FOREIGN KEY (card_id) REFERENCES cards (id) ON DELETE CASCADE;
```

## Postgres gotchas

- `interval` is a reserved word — don't name columns `interval` (use `interval_days`, V6 precedent).
- Recreating a constraint = `DROP CONSTRAINT <name>, ADD CONSTRAINT ...` in one `ALTER TABLE` (see V8).
- Seed data goes in migrations too (V9 seeds starter decks) — idempotency: guard with `WHERE NOT EXISTS` if rerunnable behavior matters.

## Verification steps

1. Write `V<n>__name.sql`.
2. Update entity/mapper to match (`ddl-auto=validate` will fail boot on mismatch).
3. Run the app or `./gradlew test --tests "*FlywayMigration*"` (Testcontainers integration test validates V1→latest).
4. Update `docs/BACKEND.md` migration list + relevant schema section.

## Naming reference (existing)

| Table | Context |
|---|---|
| users | identity |
| decks, cards | catalog |
| card_progress, study_attempts | study |
| user_card_progress | review |
| refresh_tokens | identity |
