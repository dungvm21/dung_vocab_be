package com.example.quizlet.repository;

import com.example.quizlet.entity.CardProgress;
import com.example.quizlet.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CardProgressRepository extends JpaRepository<CardProgress, Long> {

    Optional<CardProgress> findByUserIdAndCardId(Long userId, Long cardId);

    /** Bulk load for quiz generation / progress stats over one deck's cards. */
    List<CardProgress> findByUserIdAndCardIdIn(Long userId, Collection<Long> cardIds);

    /** Distinct users holding MCQ progress on any of the given cards (deck-deletion snapshot). */
    @Query("""
            select distinct p.user from CardProgress p
            where p.card.id in :cardIds
            """)
    List<User> findUsersByCardIds(@Param("cardIds") Collection<Long> cardIds);
}
