package com.example.quizlet.catalog.infrastructure.adapter.in.event;

import com.example.quizlet.catalog.application.event.DeckDeletedEvent;
import com.example.quizlet.shared.application.port.out.DeckLearner;
import com.example.quizlet.shared.application.port.out.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends "deck deleted" emails to everyone who studied the deck.
 *
 * Runs AFTER_COMMIT: the deck (and all dependent study rows) are guaranteed
 * gone, and any mail failure happens off-transaction — it can never roll the
 * deletion back.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeckDeletedListener {

    private final MailService mailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDeckDeleted(DeckDeletedEvent event) {
        for (DeckLearner learner : event.learners()) {
            try {
                mailService.sendDeckDeletedNotice(learner, event.deckTitle(), event.ownerUsername());
            } catch (Exception e) {
                // One bad recipient must not stop the rest of the notifications.
                log.error("Failed to notify user {} about deleted deck", learner.username(), e);
            }
        }
    }
}
