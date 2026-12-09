package com.platform.study.service.service.impl;

import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.exception.ServiceUnavailableException;
import com.platform.study.service.model.response.CardResponse;
import com.platform.study.service.model.response.DeckOwnerResponse;
import com.platform.study.service.model.response.DueCard;
import com.platform.study.service.model.sm2.Sm2UpdateRequest;
import com.platform.study.service.model.sm2.Sm2UpdateResponse;
import com.platform.study.service.service.DeckServiceClientService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.util.List;


@Service
@Slf4j
public class DeckServiceClientServiceImpl implements DeckServiceClientService {
    private final WebClient webClient;

    private static final String OWNER_URL = "/internal/decks/{deckId}/owner";
    private static final String DUE_CARDS_URL = "/internal/decks/{deckId}/due-cards";
    private static final String UPDATE_SM2_URL = "/internal/cards/{cardId}/sm2";
    private static final String CARD_URL = "/internal/cards/{cardId}";

    public DeckServiceClientServiceImpl(WebClient webClient) {
        this.webClient = webClient;
    }

    @Override
    public DeckOwnerResponse getDeckOwner(String deckId) {
        Mono<DeckOwnerResponse> call = webClient.get()
                .uri(OWNER_URL, deckId)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("Deck not found: " + deckId)))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(unavailable("fetching owner of deck " + deckId)))
                .bodyToMono(DeckOwnerResponse.class);

        return execute(call, "fetching owner of deck " + deckId);
    }

    @Override
    public List<DueCard> getDueCards(String deckId, int limit) {
        Mono<List<DueCard>> call = webClient.get()
                .uri(uriBuilder -> uriBuilder.path(DUE_CARDS_URL).queryParam("limit", limit).build(deckId))
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("Deck not found: " + deckId)))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(unavailable("fetching due cards of deck " + deckId)))
                .bodyToMono(new ParameterizedTypeReference<List<DueCard>>() {});

        List<DueCard> dueCards = execute(call, "fetching due cards of deck " + deckId);
        return dueCards != null ? dueCards : List.of();
    }

    @Override
    public Sm2UpdateResponse updateSm2(Sm2UpdateRequest sm2UpdateRequest, String cardId) {
        Mono<Sm2UpdateResponse> call = webClient.patch()
                .uri(UPDATE_SM2_URL, cardId)
                .bodyValue(sm2UpdateRequest)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("Card not found: " + cardId)))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(unavailable("updating SM-2 state of card " + cardId)))
                .bodyToMono(Sm2UpdateResponse.class);

        return execute(call, "updating SM-2 state of card " + cardId);
    }

    @Override
    public CardResponse getCard(String cardId) {
        Mono<CardResponse> call = webClient.get()
                .uri(CARD_URL, cardId)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("Card not found: " + cardId)))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(unavailable("fetching card " + cardId)))
                .bodyToMono(CardResponse.class);

        return execute(call, "fetching card " + cardId);
    }

    /**
     * Blocks for the result. Connection failures and timeouts (WebClientRequestException) become
     * ServiceUnavailableException, so the caller gets 503 instead of a generic 500.
     */
    private <T> T execute(Mono<T> call, String action) {
        return call
                .onErrorMap(WebClientRequestException.class, ex -> {
                    log.warn("deck-card-service unreachable while {}: {}", action, ex.getMessage());
                    return unavailable(action);
                })
                .block();
    }

    private static ServiceUnavailableException unavailable(String action) {
        return new ServiceUnavailableException("deck-card-service is unavailable (" + action + ")");
    }
}
