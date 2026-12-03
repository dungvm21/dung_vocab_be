package com.example.quizlet.shared.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Read-only lookups on the cards table for contexts other than catalog. */
public interface JpaCardRecordRepository extends JpaRepository<CardRecordEntity, Long> {

    Optional<CardRecordEntity> findByIdAndDeckId(Long id, Long deckId);

    List<CardRecordEntity> findByIdIn(Collection<Long> ids);
}
