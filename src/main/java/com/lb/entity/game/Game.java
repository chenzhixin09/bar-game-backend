package com.lb.entity.game;

import lombok.Data;

import java.util.*;

@Data
public class Game {

    private String gameId;
    private List<GamePlayer> players = new ArrayList<>();
    private GameStatus status = GameStatus.WAITING;
    private Deck deck;
    private Round round;
    private CardType targetCardType;

    public Game(String gameId) {
        this.gameId = gameId;
    }

    /** 添加玩家 */
    public void addPlayer(long playerId) {
        players.add(new GamePlayer(playerId));
    }

    /** 开始游戏 */
    public void start(CardType targetCardType) {
        this.status = GameStatus.PLAYING;
        this.deck = new Deck();
        this.targetCardType = targetCardType;

        for (GamePlayer p : players) {
            p.setHandCards(deck.dealCards(5));
        }

        // 开局第一个人行动
        round = new Round(players.get(0));
    }

    /** 出牌 */
    public void playCards(long playerId, List<Card> cards, CardType declareType) {
        GamePlayer player = findPlayer(playerId);
        round = new Round(player);
        round.playCards(cards, declareType);
        player.removeCards(cards);
    }

    /** 下家质疑 */
    public void challenge(long challengerId) {
        GamePlayer challenger = findPlayer(challengerId);
        round.challenge(challenger);

        boolean real = round.isDeclaredTrue();
        GamePlayer current = round.getCurrentPlayer();

        GamePlayer loser = real ? challenger : current;

        boolean hit = loser.shoot();
        if (hit) {
            loser.kill();
        }

        checkWin();
    }

    /** 判断是否只剩 1 人活着 */
    private void checkWin() {
        long aliveCount = players.stream().filter(GamePlayer::isAlive).count();
        if (aliveCount == 1) {
            status = GameStatus.FINISHED;
        }
    }

    private GamePlayer findPlayer(long id) {
        return players.stream()
                .filter(p -> p.getPlayerId() == id)
                .findFirst()
                .orElseThrow();
    }
}
