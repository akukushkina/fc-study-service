package com.platform.study.service.service;

import com.platform.study.service.model.response.CardResponse;
import com.platform.study.service.model.response.DeckOwnerResponse;
import com.platform.study.service.model.response.DueCard;
import com.platform.study.service.model.sm2.Sm2UpdateRequest;
import com.platform.study.service.model.sm2.Sm2UpdateResponse;

import java.util.List;

public interface DeckServiceClientService {

    DeckOwnerResponse getDeckOwner(String deckId);

    List<DueCard> getDueCards(String deckId, int limit);

    Sm2UpdateResponse updateSm2(Sm2UpdateRequest sm2UpdateRequest, String cardId);

    CardResponse getCard(String cardId);
}
