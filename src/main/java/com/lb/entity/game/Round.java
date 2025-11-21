package com.lb.entity.game;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Data
public class Round {
    private List<GamePlayer> players; // 当前轮的玩家
    private int currentIndex = 0;      // 当前玩家轮到谁
    private CardType targetCardType;   // 本轮目标牌
    private List<Card> playedCards = new ArrayList<>();
    private GamePlayer challenger;     // 质疑者

    public Round(List<GamePlayer> players) {
        this.players = players.stream().filter(GamePlayer::isAlive).collect(Collectors.toList());
        // Round自己选择目标牌
        this.targetCardType = CardType.values()[new Random().nextInt(3)]; // Q/K/A

        // 为本轮创建新的牌堆并发牌
        Deck roundDeck = new Deck();
        for (GamePlayer player : this.players) {
            if (player.isAlive()) {
                // 清空旧牌并发新牌
                player.getHandCards().clear();
                player.getHandCards().addAll(roundDeck.dealCards(5));
                // 重置左轮手枪
                player.reloadRevolver();
            }
        }
    }

    public GamePlayer getCurrentPlayer() {
        return players.get(currentIndex);
    }

    public void playCards(GamePlayer player, List<Card> cards) {
        if (player != getCurrentPlayer()) {
            throw new IllegalStateException("不是当前玩家回合");
        }
        playedCards = cards;
        player.removeCards(cards);
    }

    public void challenge(GamePlayer challenger) {
        if (challenger != getCurrentPlayer()) {
            throw new IllegalStateException("不是当前玩家回合");
        }
        this.challenger = challenger;
        boolean real = playedCards.stream().allMatch(c ->
                c.getType() == targetCardType || c.getType() == CardType.JOKER
        );

        GamePlayer current = getCurrentPlayer();
        GamePlayer loser = real ? challenger : current;

        boolean hit = loser.shoot();
        if (hit) {
            loser.setAlive(false);
        }

        endRound();
    }

    private void endRound() {
        // 重置轮次状态，发牌逻辑移到下一轮的构造函数中
        currentIndex = 0;
        playedCards.clear();
        challenger = null;
    }

    public void nextPlayer() {
        do {
            currentIndex = (currentIndex + 1) % players.size();
        } while (!players.get(currentIndex).isAlive());
    }

    public boolean isRoundFinished() {
        // 当有人质疑后，本轮就结束了（不管是否有人死亡）
        return challenger != null;
    }
}

