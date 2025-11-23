package com.lb.entity.game;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Data
public class GamePlayer {
    private long playerId;

    private List<Card> handCards = new ArrayList<>();

    private boolean alive = true;

    @JsonIgnore  // 不序列化左轮信息，防止被前端看到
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
