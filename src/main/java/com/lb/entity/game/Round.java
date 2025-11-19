package com.lb.entity.game;

import lombok.Data;

import java.util.List;

@Data
public class Round {

    private GamePlayer currentPlayer;
    private List<Card> playedCards;
    private CardType declaredType;
    private GamePlayer challenger;

    public Round(GamePlayer currentPlayer) {
        this.currentPlayer = currentPlayer;
    }

    public void playCards(List<Card> cards, CardType declaredType) {
        this.playedCards = cards;
        this.declaredType = declaredType;
    }

    public void challenge(GamePlayer challenger) {
        this.challenger = challenger;
    }

    public boolean isDeclaredTrue() {
        return playedCards.stream().allMatch(c ->
                c.getType() == declaredType || c.getType() == CardType.JOKER
        );
    }

}

