package com.lb.message.vo.game;

import lombok.Data;

@Data
public class PlayCardsVO {
    private Long gameId;         // 游戏ID
    private Long playerId;       // 出牌玩家（必须包含，前端需要知道谁出牌）
    private int cardsCount;      // 出牌数量（不要包含牌面明文）
    private String declaredType; // 选填：玩家声明的牌面类型（如 "Q"），若不想广播可不填
    private Long nextPlayerId;   // 下一个应出牌的玩家ID（方便前端直接高亮）
    private Integer roundNumber; // 可选：当前轮次编号
}
