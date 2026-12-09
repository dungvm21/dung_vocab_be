package com.example.quizlet.catalog.application.service;

import com.example.quizlet.catalog.application.dto.DeckResponse;
import com.example.quizlet.catalog.application.dto.FavoriteDeckResponse;
import com.example.quizlet.catalog.application.event.DeckDeletedEvent;
import com.example.quizlet.catalog.application.port.out.DeckFavoriteStore;
import com.example.quizlet.catalog.application.port.out.DeckRepository;
import com.example.quizlet.catalog.application.port.out.ReviewParticipantReader;
import com.example.quizlet.catalog.application.port.out.StudyParticipantReader;
import com.example.quizlet.catalog.domain.model.Card;
import com.example.quizlet.catalog.domain.model.Deck;
import com.example.quizlet.shared.application.port.out.DeckLearner;
import com.example.quizlet.shared.domain.exception.AccessDeniedException;
import com.example.quizlet.shared.domain.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DeckServiceImpl#delete}: owner guard, learner
 * snapshot across the three study tables, event publication contract.
 * (Deck deletion itself relies on DB-level ON DELETE CASCADE — V8.)
 */
@ExtendWith(MockitoExtension.class)
class DeckServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long LEARNER_ID = 2L;
    private static final Long OTHER_LEARNER_ID = 3L;
    private static final Long DECK_ID = 10L;

    @Mock
    private DeckRepository deckRepository;
    @Mock
    private DeckFavoriteStore favoriteStore;
    @Mock
    private StudyParticipantReader studyParticipantReader;
    @Mock
    private ReviewParticipantReader reviewParticipantReader;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeckServiceImpl service;

    private final DeckLearner learner = new DeckLearner(LEARNER_ID, "learner", "learner@example.com");
    private final DeckLearner otherLearner = new DeckLearner(OTHER_LEARNER_ID, "learner2", "learner2@example.com");
    private final DeckLearner ownerLearner = new DeckLearner(OWNER_ID, "owner", "owner@example.com");

    @Test
    @DisplayName("delete: non-owner → AccessDeniedException, nothing deleted")
    void deleteNonOwnerForbidden() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck("owner")));

        assertThatThrownBy(() -> service.delete(DECK_ID, LEARNER_ID))
                .isInstanceOf(AccessDeniedException.class);
        verify(deckRepository, never()).delete(any(Deck.class));
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("delete: unknown deck → 404")
    void deleteUnknownDeck404() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(DECK_ID, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("delete: collects learners from all three tables, dedups by id, excludes owner")
    void deleteSnapshotsAndDedupsLearners() {
        Deck deck = deck("owner", card(100L), card(101L));
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        // Same learner returned by two different tables → must receive ONE email.
        when(studyParticipantReader.findStudyAttemptUsersByDeckId(DECK_ID))
                .thenReturn(List.of(learner, otherLearner));
        when(studyParticipantReader.findCardProgressUsersByCardIds(anyList()))
                .thenReturn(List.of(learner));
        when(reviewParticipantReader.findUsersByCardIds(anyList()))
                .thenReturn(List.of(learner));

        service.delete(DECK_ID, OWNER_ID);

        verify(deckRepository).delete(deck);
        ArgumentCaptor<DeckDeletedEvent> captor = ArgumentCaptor.forClass(DeckDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        DeckDeletedEvent event = captor.getValue();

        assertThat(event.deckTitle()).isEqualTo("Animals");
        assertThat(event.ownerUsername()).isEqualTo("owner");
        assertThat(event.learners())
                .extracting(DeckLearner::userId)
                .containsExactlyInAnyOrder(LEARNER_ID, OTHER_LEARNER_ID);
    }

    @Test
    @DisplayName("delete: no learners → deck deleted, no event published")
    void deleteWithoutLearnersPublishesNothing() {
        Deck deck = deck("owner");
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        when(studyParticipantReader.findStudyAttemptUsersByDeckId(DECK_ID)).thenReturn(List.of());

        service.delete(DECK_ID, OWNER_ID);

        verify(deckRepository).delete(deck);
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(studyParticipantReader, never()).findCardProgressUsersByCardIds(anyList());
        verify(reviewParticipantReader, never()).findUsersByCardIds(anyList());
    }

    @Test
    @DisplayName("delete: owner who also studied their own deck gets no self-notification")
    void deleteExcludesOwnerFromLearners() {
        Deck deck = deck("owner", card(100L));
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck));
        when(studyParticipantReader.findStudyAttemptUsersByDeckId(DECK_ID)).thenReturn(List.of(ownerLearner));
        when(studyParticipantReader.findCardProgressUsersByCardIds(anyList()))
                .thenReturn(List.of(ownerLearner, learner));
        when(reviewParticipantReader.findUsersByCardIds(anyList())).thenReturn(List.of());

        service.delete(DECK_ID, OWNER_ID);

        ArgumentCaptor<DeckDeletedEvent> captor = ArgumentCaptor.forClass(DeckDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().learners())
                .extracting(DeckLearner::userId)
                .containsExactly(LEARNER_ID);
    }

    // ---------- favorites ----------

    private static final Pageable PAGEABLE = PageRequest.of(0, 20);

    @Test
    @DisplayName("toggleFavorite: not yet favorited → save called, favorited=true")
    void toggleFavoriteAdds() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(publicDeck()));
        when(favoriteStore.existsByUserIdAndDeckId(LEARNER_ID, DECK_ID)).thenReturn(false);

        FavoriteDeckResponse response = service.toggleFavorite(DECK_ID, LEARNER_ID);

        assertThat(response.deckId()).isEqualTo(DECK_ID);
        assertThat(response.favorited()).isTrue();
        verify(favoriteStore).save(LEARNER_ID, DECK_ID);
        verify(favoriteStore, never()).delete(LEARNER_ID, DECK_ID);
    }

    @Test
    @DisplayName("toggleFavorite: already favorited → delete called, favorited=false")
    void toggleFavoriteRemoves() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(publicDeck()));
        when(favoriteStore.existsByUserIdAndDeckId(LEARNER_ID, DECK_ID)).thenReturn(true);

        FavoriteDeckResponse response = service.toggleFavorite(DECK_ID, LEARNER_ID);

        assertThat(response.favorited()).isFalse();
        verify(favoriteStore).delete(LEARNER_ID, DECK_ID);
        verify(favoriteStore, never()).save(LEARNER_ID, DECK_ID);
    }

    @Test
    @DisplayName("toggleFavorite: hidden private deck of another user → 404, store untouched")
    void toggleFavoriteHiddenDeck404() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck("owner")));

        assertThatThrownBy(() -> service.toggleFavorite(DECK_ID, LEARNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(favoriteStore);
    }

    @Test
    @DisplayName("getFavoriteDecks: maps every deck with favorited=true")
    void getFavoriteDecksMapsFavoritedTrue() {
        when(favoriteStore.findFavoriteDecks(LEARNER_ID, PAGEABLE))
                .thenReturn(new PageImpl<>(List.of(publicDeck()), PAGEABLE, 1));

        List<DeckResponse> content = service.getFavoriteDecks(LEARNER_ID, PAGEABLE).getContent();

        assertThat(content).hasSize(1);
        assertThat(content.get(0).id()).isEqualTo(DECK_ID);
        assertThat(content.get(0).favorited()).isTrue();
    }

    @Test
    @DisplayName("searchPublic: authenticated → one batched id query flags favorites")
    void searchPublicEnrichesFavoritesForAuthenticated() {
        Deck favorited = publicDeck();
        Deck notFavorited = Deck.builder().id(11L).title("Other").creatorId(OWNER_ID)
                .creatorUsername("owner").isPublic(true).build();
        when(deckRepository.searchPublicDecks(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(favorited, notFavorited), PAGEABLE, 2));
        when(favoriteStore.findFavoriteDeckIds(LEARNER_ID)).thenReturn(List.of(DECK_ID));

        List<DeckResponse> content = service.searchPublic(LEARNER_ID, null, null, PAGEABLE).getContent();

        assertThat(content).extracting(DeckResponse::favorited)
                .containsExactly(true, false);
        verify(favoriteStore).findFavoriteDeckIds(LEARNER_ID);
    }

    @Test
    @DisplayName("searchPublic: anonymous → favorited flags null, no store call")
    void searchPublicAnonymousSkipsEnrichment() {
        when(deckRepository.searchPublicDecks(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(publicDeck()), PAGEABLE, 1));

        List<DeckResponse> content = service.searchPublic(null, null, null, PAGEABLE).getContent();

        assertThat(content).hasSize(1);
        assertThat(content.get(0).favorited()).isNull();
        verifyNoInteractions(favoriteStore);
    }

    @Test
    @DisplayName("getById: authenticated → favorited flag from exists check")
    void getByIdAuthenticatedCarriesFavoritedFlag() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(publicDeck()));
        when(favoriteStore.existsByUserIdAndDeckId(LEARNER_ID, DECK_ID)).thenReturn(true);

        DeckResponse response = service.getById(DECK_ID, LEARNER_ID);

        assertThat(response.favorited()).isTrue();
    }

    @Test
    @DisplayName("getById: anonymous → favorited flag null, no store call")
    void getByIdAnonymousFavoritedNull() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(publicDeck()));

        DeckResponse response = service.getById(DECK_ID, null);

        assertThat(response.favorited()).isNull();
        verifyNoInteractions(favoriteStore);
    }

    // ---------- fork ----------

    @Test
    @DisplayName("fork: viewable public deck → private copy saved once (cards ride the cascade), favorited=false")
    void forkSavesPrivateCopyViaCascade() {
        Deck source = Deck.builder()
                .id(DECK_ID)
                .title("Animals")
                .description("D")
                .category("C")
                .creatorId(OWNER_ID)
                .creatorUsername("owner")
                .isPublic(true)
                .cards(new ArrayList<>(List.of(card(100L), card(101L))))
                .build();
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(source));
        // Adapter semantics: save returns the persisted aggregate (fresh id, real creator username).
        when(deckRepository.save(any(Deck.class))).thenAnswer(inv -> {
            Deck copy = inv.getArgument(0);
            return Deck.builder()
                    .id(99L)
                    .title(copy.getTitle())
                    .description(copy.getDescription())
                    .category(copy.getCategory())
                    .creatorId(copy.getCreatorId())
                    .creatorUsername("learner")
                    .createdAt(copy.getCreatedAt())
                    .isPublic(copy.isPublic())
                    .cards(copy.getCards())
                    .build();
        });

        DeckResponse response = service.fork(DECK_ID, LEARNER_ID);

        assertThat(response.id()).isEqualTo(99L);
        assertThat(response.isPublic()).isFalse();
        assertThat(response.creatorId()).isEqualTo(LEARNER_ID);
        assertThat(response.favorited()).isFalse();

        ArgumentCaptor<Deck> captor = ArgumentCaptor.forClass(Deck.class);
        verify(deckRepository).save(captor.capture());
        Deck persisted = captor.getValue();
        assertThat(persisted.getId()).isNull();
        assertThat(persisted.isPublic()).isFalse();
        assertThat(persisted.getCreatorId()).isEqualTo(LEARNER_ID);
        assertThat(persisted.getCards()).extracting(Card::getId).containsOnlyNulls();
        assertThat(persisted.getCards()).extracting(Card::getTerm)
                .containsExactly("t", "t"); // card(100L) and card(101L) both use term "t"
    }

    @Test
    @DisplayName("fork: hidden private deck of another user → 404, nothing saved")
    void forkHiddenPrivateDeck404() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.of(deck("owner")));

        assertThatThrownBy(() -> service.fork(DECK_ID, LEARNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(deckRepository, never()).save(any(Deck.class));
    }

    @Test
    @DisplayName("fork: unknown deck → 404, nothing saved")
    void forkUnknownDeck404() {
        when(deckRepository.findById(DECK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.fork(DECK_ID, LEARNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(deckRepository, never()).save(any(Deck.class));
    }

    // ---------- helpers ----------

    private Deck publicDeck() {
        return Deck.builder()
                .id(DECK_ID)
                .title("Animals")
                .creatorId(OWNER_ID)
                .creatorUsername("owner")
                .isPublic(true)
                .cards(new ArrayList<>())
                .build();
    }

    private Deck deck(String ownerUsername, Card... cards) {
        return Deck.builder()
                .id(DECK_ID)
                .title("Animals")
                .creatorId(OWNER_ID)
                .creatorUsername(ownerUsername)
                .cards(new ArrayList<>(List.of(cards)))
                .build();
    }

    private Card card(Long id) {
        return Card.builder().id(id).term("t").definition("d").deckId(DECK_ID).build();
    }
}
