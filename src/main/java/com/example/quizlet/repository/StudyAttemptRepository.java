package com.example.quizlet.repository;

import com.example.quizlet.entity.StudyAttempt;
import com.example.quizlet.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudyAttemptRepository extends JpaRepository<StudyAttempt, Long> {

    /** Distinct users who ever answered a quiz in this deck (deck-deletion snapshot). */
    @Query("""
            select distinct a.user from StudyAttempt a
            where a.deck.id = :deckId
            """)
    List<User> findUsersByDeckId(@Param("deckId") Long deckId);
}
