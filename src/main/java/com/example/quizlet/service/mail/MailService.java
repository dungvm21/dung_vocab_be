package com.example.quizlet.service.mail;

import com.example.quizlet.entity.User;

/**
 * Outgoing email contract. Implementations decide transport (log, SMTP, ...);
 * callers only describe intent. Delivery must never break the business
 * transaction that triggered it — callers publish events, listeners call here
 * asynchronously after commit.
 */
public interface MailService {

    /** Notifies a learner that a deck they studied has been deleted by its owner. */
    void sendDeckDeletedNotice(User recipient, String deckTitle, String ownerUsername);
}
