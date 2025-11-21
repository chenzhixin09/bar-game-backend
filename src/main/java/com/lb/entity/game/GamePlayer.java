package com.lb.entity.game;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Data
public class GamePlayer {
    private long playerId;
    private List<Card> handCards = new ArrayList<>();
    private boolean alive = true;

    // 左轮六个槽位，true表示有子弹
    private boolean[] revolver = new boolean[6];

    public GamePlayer(long playerId) {
        this.playerId = playerId;
        // 初始化左轮：随机一个槽位放一颗子弹
        reloadRevolver();
    }

    public void reloadRevolver() {
        revolver = new boolean[6];
        int bulletIndex = new Random().nextInt(6);
        revolver[bulletIndex] = true;
    }

    public boolean shoot() {
        int slot = new Random().nextInt(6);
        return revolver[slot];
    }

    public void removeCards(List<Card> cards) {
        handCards.removeAll(cards);
    }

    public boolean hasNoCards() {
        return handCards.isEmpty();
    }
}
