package com.lb.entity.room;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 游戏会话实体类
 * 职责单一：只负责游戏进行时的状态管理
 * 状态明确：通过枚举明确定义游戏状态
 * 可扩展：预留了扩展字段和灵活配置
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("game_session")
public class GameSession {

    /**
     * 游戏会话ID - 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 关联的房间ID
     */
    @TableField("room_id")
    private Long roomId;

    /**
     * 游戏状态
     */
    @TableField("game_status")
    private GameStatus gameStatus;

    /**
     * 当前回合数
     */
    @TableField("current_round")
    private Integer currentRound;

    /**
     * 总回合数
     */
    @TableField("total_rounds")
    private Integer totalRounds;

    /**
     * 当前正在行动的玩家ID
     */
    @TableField("current_player_id")
    private Long currentPlayerId;

    /**
     * 当前阶段（讨论阶段、投票阶段等）
     */
    @TableField("current_phase")
    private GamePhase currentPhase;

    /**
     * 回合开始时间
     */
    @TableField("round_start_time")
    private LocalDateTime roundStartTime;

    /**
     * 回合结束时间
     */
    @TableField("round_end_time")
    private LocalDateTime roundEndTime;

    /**
     * 游戏配置 - JSON格式存储游戏规则等配置
     */
    @TableField("game_config")
    private String gameConfig;

    /**
     * 游戏数据 - JSON格式存储游戏过程中的动态数据
     */
    @TableField("game_data")
    private String gameData;

    /**
     * 获胜者ID - 游戏结束时设置
     */
    @TableField("winner_id")
    private Long winnerId;

    /**
     * 游戏结束原因
     */
    @TableField("end_reason")
    private String endReason;

    /**
     * 游戏开始时间
     */
    @TableField("game_start_time")
    private LocalDateTime gameStartTime;

    /**
     * 游戏结束时间
     */
    @TableField("game_end_time")
    private LocalDateTime gameEndTime;

    /**
     * 游戏持续时间（秒）
     */
    @TableField("duration_seconds")
    private Integer durationSeconds;

    /**
     * 创建时间
     */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /**
     * 游戏状态枚举
     */
    public enum GameStatus {
        INITIALIZING(1, "初始化中"),      // 游戏刚创建，正在初始化
        WAITING_START(2, "等待开始"),    // 等待所有玩家确认开始
        IN_PROGRESS(3, "进行中"),        // 游戏正常进行
        PAUSED(4, "暂停中"),            // 游戏暂停（管理员操作）
        FINISHED(5, "已结束"),          // 游戏正常结束
        ABORTED(6, "异常终止");         // 游戏异常终止

        private final Integer code;
        private final String description;

        GameStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static GameStatus fromCode(Integer code) {
            for (GameStatus status : values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("Unknown game status code: " + code);
        }
    }

    /**
     * 游戏阶段枚举
     */
    public enum GamePhase {
        PREPARATION(1, "准备阶段"),        // 游戏开始前的准备
        DISCUSSION(2, "讨论阶段"),        // 玩家讨论阶段
        VOTING(3, "投票阶段"),            // 投票阶段
        REVELATION(4, "揭晓阶段"),        // 揭晓结果阶段
        ROUND_END(5, "回合结束");         // 回合结束，结算

        private final Integer code;
        private final String description;

        GamePhase(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static GamePhase fromCode(Integer code) {
            for (GamePhase phase : values()) {
                if (phase.code.equals(code)) {
                    return phase;
                }
            }
            throw new IllegalArgumentException("Unknown game phase code: " + code);
        }
    }

    // 业务逻辑方法

    /**
     * 检查游戏是否在进行中
     */
    public boolean isInProgress() {
        return gameStatus == GameStatus.IN_PROGRESS;
    }

    /**
     * 检查游戏是否已结束
     */
    public boolean isFinished() {
        return gameStatus == GameStatus.FINISHED || gameStatus == GameStatus.ABORTED;
    }

    /**
     * 开始游戏
     */
    public void startGame() {
        this.gameStatus = GameStatus.IN_PROGRESS;
        this.gameStartTime = LocalDateTime.now();
        this.currentRound = 1;
        this.currentPhase = GamePhase.PREPARATION;
    }

    /**
     * 结束游戏
     */
    public void endGame(Long winnerId, String endReason) {
        this.gameStatus = GameStatus.FINISHED;
        this.winnerId = winnerId;
        this.endReason = endReason;
        this.gameEndTime = LocalDateTime.now();

        if (this.gameStartTime != null) {
            this.durationSeconds = (int) java.time.Duration
                    .between(this.gameStartTime, this.gameEndTime)
                    .getSeconds();
        }
    }

    /**
     * 异常终止游戏
     */
    public void abortGame(String reason) {
        this.gameStatus = GameStatus.ABORTED;
        this.endReason = reason;
        this.gameEndTime = LocalDateTime.now();

        if (this.gameStartTime != null) {
            this.durationSeconds = (int) java.time.Duration
                    .between(this.gameStartTime, this.gameEndTime)
                    .getSeconds();
        }
    }

    /**
     * 进入下一回合
     */
    public void nextRound() {
        if (this.currentRound == null) {
            this.currentRound = 1;
        } else {
            this.currentRound++;
        }
        this.currentPhase = GamePhase.PREPARATION;
        this.roundStartTime = LocalDateTime.now();
    }

    /**
     * 切换到指定阶段
     */
    public void switchPhase(GamePhase phase) {
        this.currentPhase = phase;
        if (phase == GamePhase.DISCUSSION) {
            this.roundStartTime = LocalDateTime.now();
        }
    }

    /**
     * 设置当前玩家
     */
    public void setCurrentPlayer(Long playerId) {
        this.currentPlayerId = playerId;
    }

    /**
     * 检查当前回合是否超时
     * @param timeoutSeconds 超时时间（秒）
     */
    public boolean isCurrentRoundTimeout(int timeoutSeconds) {
        if (roundStartTime == null) {
            return false;
        }
        return roundStartTime.isBefore(LocalDateTime.now().minusSeconds(timeoutSeconds));
    }
}