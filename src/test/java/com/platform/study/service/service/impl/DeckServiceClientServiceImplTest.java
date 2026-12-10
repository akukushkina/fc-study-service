package com.platform.study.service.service.impl;

import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.exception.ServiceUnavailableException;
import com.platform.study.service.model.response.CardResponse;
import com.platform.study.service.model.response.DeckOwnerResponse;
import com.platform.study.service.model.response.DueCard;
import com.platform.study.service.model.sm2.Sm2UpdateRequest;
import com.platform.study.service.model.sm2.Sm2UpdateResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeckServiceClientServiceImplTest {

    private ClientRequest lastRequest;

    @Test
    void getDeckOwnerCallsOwnerEndpointAndReadsBody() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.OK,
                "{\"userId\":\"1\",\"deckId\":\"deck-1\"}");

        DeckOwnerResponse owner = client.getDeckOwner("deck-1");

        assertThat(lastRequest.method()).isEqualTo(HttpMethod.GET);
        assertThat(lastRequest.url().getPath()).isEqualTo("/internal/decks/deck-1/owner");
        assertThat(owner.getUserId()).isEqualTo("1");
        assertThat(owner.getDeckId()).isEqualTo("deck-1");
    }

    @Test
    void getDeckOwnerMapsNotFound() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.NOT_FOUND, null);

        assertThatThrownBy(() -> client.getDeckOwner("deck-1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("deck-1");
    }

    @Test
    void getDeckOwnerMapsServerError() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.SERVICE_UNAVAILABLE, null);

        assertThatThrownBy(() -> client.getDeckOwner("deck-1"))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void getDueCardsCallsDueCardsEndpointAndReadsList() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.OK,
                "[{\"id\":\"card-1\",\"easeFactor\":2.5,\"interval\":0},"
                        + "{\"id\":\"card-2\",\"easeFactor\":2.6,\"interval\":6}]");

        List<DueCard> cards = client.getDueCards("deck-1", 50);

        assertThat(lastRequest.method()).isEqualTo(HttpMethod.GET);
        assertThat(lastRequest.url().getPath()).isEqualTo("/internal/decks/deck-1/due-cards");
        assertThat(lastRequest.url().getQuery()).isEqualTo("limit=50");
        assertThat(cards).extracting(DueCard::getId).containsExactly("card-1", "card-2");
    }

    @Test
    void getDueCardsReturnsEmptyListForEmptyBody() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.OK, null);

        assertThat(client.getDueCards("deck-1", 50)).isEmpty();
    }

    @Test
    void connectionFailureBecomesServiceUnavailable() {
        WebClient webClient = WebClient.builder()
                .baseUrl("http://deck-card-service")
                .exchangeFunction(request -> Mono.error(new WebClientRequestException(
                        new ConnectException("Connection refused"), request.method(), request.url(), request.headers())))
                .build();
        DeckServiceClientServiceImpl client = new DeckServiceClientServiceImpl(webClient);

        assertThatThrownBy(() -> client.getCard("card-1"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("card-1");
    }

    @Test
    void getCardCallsCardEndpointAndReadsSm2State() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.OK,
                "{\"id\":\"card-1\",\"repetition\":2,\"easeFactor\":2.5,\"interval\":6}");

        CardResponse card = client.getCard("card-1");

        assertThat(lastRequest.method()).isEqualTo(HttpMethod.GET);
        assertThat(lastRequest.url().getPath()).isEqualTo("/internal/cards/card-1");
        assertThat(card.id()).isEqualTo("card-1");
        assertThat(card.easeFactor()).isEqualTo(2.5f);
        assertThat(card.interval()).isEqualTo(6);
    }

    @Test
    void getCardMapsNotFound() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.NOT_FOUND, null);

        assertThatThrownBy(() -> client.getCard("card-1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("card-1");
    }

    @Test
    void updateSm2SendsPatchToSm2Endpoint() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.OK,
                "{\"easeFactor\":2.6,\"interval\":15,\"nextReviewDate\":\"2026-12-20\"}");
        Sm2UpdateRequest request = Sm2UpdateRequest.builder()
                .easeFactor(2.6f).interval(15).nextReviewDate(LocalDate.of(2026, 12, 20)).build();

        Sm2UpdateResponse response = client.updateSm2(request, "card-1");

        assertThat(lastRequest.method()).isEqualTo(HttpMethod.PATCH);
        assertThat(lastRequest.url().getPath()).isEqualTo("/internal/cards/card-1/sm2");
        assertThat(response.getInterval()).isEqualTo(15);
        assertThat(response.getNextReviewDate()).isEqualTo(LocalDate.of(2026, 12, 20));
    }

    @Test
    void updateSm2MapsServerError() {
        DeckServiceClientServiceImpl client = clientRespondingWith(HttpStatus.INTERNAL_SERVER_ERROR, null);
        Sm2UpdateRequest request = Sm2UpdateRequest.builder()
                .easeFactor(2.6f).interval(15).nextReviewDate(LocalDate.now()).build();

        assertThatThrownBy(() -> client.updateSm2(request, "card-1"))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    private DeckServiceClientServiceImpl clientRespondingWith(HttpStatus status, String json) {
        WebClient webClient = WebClient.builder()
                .baseUrl("http://deck-card-service")
                .exchangeFunction(request -> {
                    lastRequest = request;
                    ClientResponse.Builder response = ClientResponse.create(status)
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
                    if (json != null) {
                        response.body(json);
                    }
                    return Mono.just(response.build());
                })
                .build();
        return new DeckServiceClientServiceImpl(webClient);
    }
}
