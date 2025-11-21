package com.lb.message.VO.game;

import com.lb.entity.game.GamePlayer;
import com.lb.entity.game.Round;
import lombok.Data;

import java.util.List;

@Data
public class StartGameVO {

    private Long gameId;

    private List<GamePlayer> gamePlayers;

    private Round round;
}
