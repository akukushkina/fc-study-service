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
import reactor.core.publisher.Mono;


import java.util.List;


@Service
@Slf4j
public class DeckServiceClientServiceImpl implements DeckServiceClientService {
    private final WebClient webClient;

    private static final String getOwnerUrl = "/internal/decks/{deckId}/owner";
    private static final String getDueCardsUrl = "/internal/decks/{deckId}/due-cards";
    private static final String getSm2UpdateUrl = "/internal/cards/{cardId}/sm2";
    private static final String getCardInfoUrl = "/internal/cards/{cardId}";

    public DeckServiceClientServiceImpl(WebClient webClient) {
        this.webClient = webClient;
    }

    @Override
    public DeckOwnerResponse getDeckOwner(String deckId) {

        DeckOwnerResponse deckOwnerResponse = webClient.get()
                .uri(getOwnerUrl, deckId)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("Deck not found: " + deckId)))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(new ServiceUnavailableException("5xx error has been thrown")
                ))
                .bodyToMono(DeckOwnerResponse.class)
                .block();

        return deckOwnerResponse;
    }

    @Override
    public List<DueCard> getDueCards(String deckId, int limit) {

        List<DueCard> dueCardList = webClient.get()
                .uri(getDueCardsUrl, deckId)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("No cards found")))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(new ServiceUnavailableException("5xx error has been thrown while fetcing cards")))
                .bodyToMono(new ParameterizedTypeReference<List<DueCard>>() {})
                .block();


        return dueCardList;
    }

    @Override
    public Sm2UpdateResponse updateSm2(Sm2UpdateRequest sm2UpdateRequest, String cardId){
        Sm2UpdateResponse sm2UpdateResponse = webClient.patch()
                .uri(getSm2UpdateUrl, cardId)
                .bodyValue(sm2UpdateRequest)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("No card found")))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(new ServiceUnavailableException("5xx error has been thrown")
                        ))
                .bodyToMono(Sm2UpdateResponse.class)
                .block();

        return sm2UpdateResponse;
    }

    @Override
    public CardResponse getCard(String cardId) {

        CardResponse cardInfo = webClient.get()
                .uri(getCardInfoUrl, cardId)
                .retrieve()
                .onStatus(status -> status.value() == 404,
                        resp -> Mono.error(new ResourceNotFoundException("Card not found: " + cardId)))
                .onStatus(HttpStatusCode::is5xxServerError,
                        resp -> Mono.error(new ServiceUnavailableException("5xx error has been thrown while fetcing cards")))
                .bodyToMono(CardResponse.class)
                .block();

        return cardInfo;
    }
}
