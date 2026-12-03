package com.example.quizlet.catalog.infrastructure.adapter.in.event;

import com.example.quizlet.catalog.application.dto.CardRequest;
import com.example.quizlet.catalog.application.dto.DeckRequest;
import com.example.quizlet.catalog.application.port.in.CardService;
import com.example.quizlet.catalog.application.port.in.DeckService;
import com.example.quizlet.identity.application.dto.LoginRequest;
import com.example.quizlet.identity.application.dto.RegisterRequest;
import com.example.quizlet.identity.application.port.in.AuthService;
import com.example.quizlet.review.application.port.in.ReviewService;
import com.example.quizlet.shared.application.port.out.DeckLearner;
import com.example.quizlet.shared.application.port.out.MailService;
import com.example.quizlet.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * Deck-deletion notification flow against the real database.
 *
 * Proves the transactional boundary behavior:
 *  - commit path: learner mail fires AFTER_COMMIT (async — verified with
 *    Mockito timeout, no Thread.sleep)
 *  - rollback path: the event listener NEVER fires (AFTER_COMMIT), and the
 *    deck survives the failed transaction
 */
class DeckDeletedEventIntegrationTest extends IntegrationTestBase {

    @Autowired
    AuthService authService;

    @Autowired
    DeckService deckService;

    @Autowired
    CardService cardService;

    @Autowired
    ReviewService reviewService;

    @Autowired
    PlatformTransactionManager transactionManager;

    @MockBean
    MailService mailService;

    /** owner + deck with one card; learner enrolled via review save. Returns ids. */
    private record Fixture(long ownerId, long learnerId, long deckId, long cardId,
                           String deckTitle, String ownerUsername, String learnerUsername) {
    }

    private Fixture createDeckWithLearner(String tag) {
        var ownerReg = authService.register(new RegisterRequest(
                tag + "_owner", tag + "_owner@test.io", "Password1"));
        var learnerReg = authService.register(new RegisterRequest(
                tag + "_learner", tag + "_learner@test.io", "Password1"));
        long ownerId = ownerReg.id();
        long learnerId = learnerReg.id();

        String title = "Deck " + tag;
        long deckId = deckService.create(
                new DeckRequest(title, "d", "test", true), ownerId).id();
        long cardId = cardService.create(deckId,
                new CardRequest("term", "def", "hint"), ownerId).id();

        // Learner presence in the deletion snapshot: a saved review row.
        reviewService.saveToReviewList(cardId, learnerId);
        return new Fixture(ownerId, learnerId, deckId, cardId, title,
                tag + "_owner", tag + "_learner");
    }

    @Test
    void deleteOnCommit_notifiesLearnerAfterCommit_notOwner() {
        Fixture f = createDeckWithLearner("commit_" + uniq());

        deckService.delete(f.deckId(), f.ownerId()); // commits

        // Async AFTER_COMMIT listener — Mockito's timeout() waits, no sleeps.
        verify(mailService, timeout(5000)).sendDeckDeletedNotice(
                argThat(l -> f.learnerId() == l.userId()
                        && f.learnerUsername().equals(l.username())),
                eq(f.deckTitle()), eq(f.ownerUsername()));

        // Owner must never be notified (self-exclusion).
        verify(mailService, never()).sendDeckDeletedNotice(
                argThat(l -> f.ownerId() == l.userId()), any(), any());

        // Deck really gone.
        var ownerDecks = deckService.getMyDecks(f.ownerId(),
                org.springframework.data.domain.PageRequest.of(0, 50));
        assertThat(ownerDecks.getContent()).isEmpty();
    }

    @Test
    void deleteOnRollback_noMail_deckSurvives() {
        Fixture f = createDeckWithLearner("rollback_" + uniq());
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);

        // Delete inside a transaction that then rolls back.
        assertThatThrownBy(() -> txTemplate.executeWithoutResult(status -> {
            deckService.delete(f.deckId(), f.ownerId()); // REQUIRED → joins this tx
            throw new IllegalStateException("forced rollback");
        })).isInstanceOf(IllegalStateException.class);

        // AFTER_COMMIT listener must not have fired for this deck.
        verify(mailService, timeout(1000).times(0)).sendDeckDeletedNotice(
                any(), eq(f.deckTitle()), any());

        // The deck survives the rollback.
        var deck = deckService.getById(f.deckId(), f.ownerId());
        assertThat(deck.id()).isEqualTo(f.deckId());
        assertThat(deck.title()).isEqualTo(f.deckTitle());

        // The learner's saved-review row survives too (no cascade fired).
        var savedIds = reviewService.savedCardIds(f.learnerId());
        assertThat(savedIds).contains(f.cardId());
    }
}
