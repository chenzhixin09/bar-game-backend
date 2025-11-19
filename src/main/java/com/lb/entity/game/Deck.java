package com.lb.entity.game;

import java.util.*;

public class Deck {
    private final List<Card> cards = new ArrayList<>();

    public Deck() {
        // 6 Q, 6 K, 6 A
        for (int i = 0; i < 6; i++) {
            cards.add(new Card(CardType.Q));
            cards.add(new Card(CardType.K));
            cards.add(new Card(CardType.A));
        }
        // 2 Joker
        cards.add(new Card(CardType.JOKER));
        cards.add(new Card(CardType.JOKER));

        Collections.shuffle(cards);
    }

    public List<Card> dealCards(int count) {
        List<Card> result = new ArrayList<>(cards.subList(0, count));
        cards.subList(0, count).clear();
        return result;
    }
}
