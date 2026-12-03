package com.example.quizlet.service.mail.impl;

import com.example.quizlet.entity.User;
import com.example.quizlet.service.mail.MailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Dev implementation of {@link MailService}: writes the email to the log
 * instead of sending it. No SMTP credentials needed; swap in an SMTP-backed
 * implementation (spring-boot-starter-mail) for production.
 */
@Slf4j
@Service
public class LoggingMailService implements MailService {

    private static final String SUBJECT_TEMPLATE = "[quizlet-fake] Deck \"%s\" has been deleted";
    private static final String BODY_TEMPLATE = """
            Hi %s,

            The deck "%s" (created by %s) has been deleted by its owner.
            Your learning progress for this deck (study history, review queue) \
            has been removed as well.""";

    @Override
    public void sendDeckDeletedNotice(User recipient, String deckTitle, String ownerUsername) {
        // Simulated send: everything a real impl would need is right here.
        log.info("[MAIL:DEV] to=<{} {}> subject=\"{}\" body=\"{}\"",
                recipient.getUsername(),
                recipient.getEmail(),
                SUBJECT_TEMPLATE.formatted(deckTitle),
                BODY_TEMPLATE.formatted(recipient.getUsername(), deckTitle, ownerUsername));
    }
}
