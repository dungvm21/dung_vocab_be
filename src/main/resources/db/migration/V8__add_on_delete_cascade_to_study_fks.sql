-- Deck deletion must sweep every per-user study record that references the
-- deck's cards. These FKs were created without an ON DELETE action, so
-- deleting a deck that anybody had studied failed with a foreign-key
-- violation (e.g. fk_progress_card). Recreate them with ON DELETE CASCADE:
-- deleting a card (or the deck) now removes all dependent learning state.

ALTER TABLE card_progress
    DROP CONSTRAINT fk_progress_card,
    ADD CONSTRAINT fk_progress_card FOREIGN KEY (card_id) REFERENCES cards (id) ON DELETE CASCADE;

ALTER TABLE study_attempts
    DROP CONSTRAINT fk_attempt_card,
    ADD CONSTRAINT fk_attempt_card FOREIGN KEY (card_id) REFERENCES cards (id) ON DELETE CASCADE;

ALTER TABLE study_attempts
    DROP CONSTRAINT fk_attempt_deck,
    ADD CONSTRAINT fk_attempt_deck FOREIGN KEY (deck_id) REFERENCES decks (id) ON DELETE CASCADE;

ALTER TABLE study_attempts
    DROP CONSTRAINT fk_attempt_selected,
    ADD CONSTRAINT fk_attempt_selected FOREIGN KEY (selected_card_id) REFERENCES cards (id) ON DELETE CASCADE;

ALTER TABLE user_card_progress
    DROP CONSTRAINT fk_ucp_card,
    ADD CONSTRAINT fk_ucp_card FOREIGN KEY (card_id) REFERENCES cards (id) ON DELETE CASCADE;
