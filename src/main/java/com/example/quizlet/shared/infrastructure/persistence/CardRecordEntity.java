package com.example.quizlet.shared.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Read-only row mapping of the catalog-owned {@code cards} table, restricted
 * to the columns other contexts (study, review) need. The catalog context owns
 * the write model ({@code catalog...CardEntity}); nothing here ever writes.
 */
@Entity
@Table(name = "cards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CardRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deck_id", nullable = false, insertable = false, updatable = false)
    private Long deckId;

    @Column(nullable = false, insertable = false, updatable = false)
    private String term;

    @Column(nullable = false, insertable = false, updatable = false)
    private String definition;

    @Column(insertable = false, updatable = false)
    private String hint;
}
