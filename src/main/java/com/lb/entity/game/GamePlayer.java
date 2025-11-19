package com.lb.entity.game;

import lombok.Data;

import java.util.List;
@Data
public class GamePlayer {

    private final long playerId;
    private List<Card> handCards;
    private Revolver revolver = new Revolver();
    private boolean alive = true;

    public GamePlayer(long playerId) {
        this.playerId = playerId;
    }



    public boolean shoot() {
        return revolver.fire();
    }



    public void kill() {
        this.alive = false;
    }



    public void removeCards(List<Card> cards) {
        handCards.removeAll(cards);
    }
}
