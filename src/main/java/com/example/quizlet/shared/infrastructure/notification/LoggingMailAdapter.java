package com.example.quizlet.shared.infrastructure.notification;

import com.example.quizlet.shared.application.port.out.DeckLearner;
import com.example.quizlet.shared.application.port.out.MailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Dev implementation of the {@link MailService} port: writes the email to the
 * log instead of sending it. No SMTP credentials needed; swap in an
 * SMTP-backed implementation for production.
 */
@Slf4j
@Service
public class LoggingMailAdapter implements MailService {

    private static final String SUBJECT_TEMPLATE = "[quizlet-fake] Deck \"%s\" has been deleted";
    private static final String BODY_TEMPLATE = """
            Hi %s,

            The deck "%s" (created by %s) has been deleted by its owner.
            Your learning progress for this deck (study history, review queue) \
            has been removed as well.""";

    @Override
    public void sendDeckDeletedNotice(DeckLearner recipient, String deckTitle, String ownerUsername) {
        // Simulated send: everything a real impl would need is right here.
        log.info("[MAIL:DEV] to=<{} {}> subject=\"{}\" body=\"{}\"",
                recipient.username(),
                recipient.email(),
                SUBJECT_TEMPLATE.formatted(deckTitle),
                BODY_TEMPLATE.formatted(recipient.username(), deckTitle, ownerUsername));
    }
}
