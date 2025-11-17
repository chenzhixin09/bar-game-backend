package com.lb.entity.room;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 游戏房间实体类
 * 职责单一：只负责房间基础信息的存储和管理
 * 状态明确：通过枚举明确定义房间状态
 * 可扩展：预留了扩展字段和灵活配置
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("game_room")
public class GameRoom {

    /**
     * 房间ID - 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 房间编号 - 6位随机数，用于玩家加入
     */
    @TableField("room_code")
    private String roomCode;

    /**
     * 房间名称 - 房主自定义
     */
    @TableField("room_name")
    private String roomName;

    /**
     * 房主ID - 外键关联用户表
     */
    @TableField("owner_id")
    private Long ownerId;

    /**
     * 房间状态 - 使用枚举管理
     */
    @TableField("room_status")
    private RoomStatus roomStatus;

    /**
     * 游戏模式 - 使用枚举管理
     */
    @TableField("game_mode")
    private GameMode gameMode;

    /**
     * 背景音乐配置
     */
    @TableField("background_music")
    private String backgroundMusic;

    /**
     * 最大玩家数量 - 默认4人
     */
    @TableField("max_players")
    private Integer maxPlayers;

    /**
     * 当前玩家数量 - 冗余字段，便于查询
     */
    @TableField("current_players")
    private Integer currentPlayers;

    /**
     * 房间密码 - 可选，私密房间
     */
    @TableField("room_password")
    private String roomPassword;

    /**
     * 房间描述 - 可选
     */
    @TableField("description")
    private String description;

    /**
     * 是否为私密房间
     */
    @TableField("is_private")
    private Boolean isPrivate;

    /**
     * 扩展配置 - JSON格式存储额外配置
     */
    @TableField("ext_config")
    private String extConfig;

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
     * 房间状态枚举
     */
    public enum RoomStatus {
        WAITING(1, "等待中"),           // 等待玩家加入
        PREPARING(2, "准备中"),         // 房主点击开始，游戏加载中
        PLAYING(3, "游戏中"),           // 游戏进行中
        PAUSED(4, "暂停中"),           // 游戏暂停（预留）
        FINISHED(5, "已结束"),         // 游戏结束
        DISMISSED(6, "已解散");        // 房间解散

        private final Integer code;
        private final String description;

        RoomStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static RoomStatus fromCode(Integer code) {
            for (RoomStatus status : values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("Unknown room status code: " + code);
        }
    }

    /**
     * 游戏模式枚举
     */
    public enum GameMode {
        CLASSIC(1, "经典模式", 4, 60),        // 经典骗子酒馆模式，4人，60秒/回合
        QUICK(2, "快速模式", 3, 30),          // 快速模式，3人，30秒/回合
        CUSTOM(3, "自定义模式", 4, 0);        // 自定义模式，时间可配置

        private final Integer code;
        private final String name;
        private final Integer defaultMaxPlayers;
        private final Integer defaultTurnSeconds;

        GameMode(Integer code, String name, Integer defaultMaxPlayers, Integer defaultTurnSeconds) {
            this.code = code;
            this.name = name;
            this.defaultMaxPlayers = defaultMaxPlayers;
            this.defaultTurnSeconds = defaultTurnSeconds;
        }

        public Integer getCode() {
            return code;
        }

        public String getName() {
            return name;
        }

        public Integer getDefaultMaxPlayers() {
            return defaultMaxPlayers;
        }

        public Integer getDefaultTurnSeconds() {
            return defaultTurnSeconds;
        }

        public static GameMode fromCode(Integer code) {
            for (GameMode mode : values()) {
                if (mode.code.equals(code)) {
                    return mode;
                }
            }
            throw new IllegalArgumentException("Unknown game mode code: " + code);
        }
    }

    // 业务逻辑方法

    /**
     * 检查房间是否可以加入
     */
    public boolean canJoin() {
        return roomStatus == RoomStatus.WAITING
               && currentPlayers < maxPlayers;
    }

    /**
     * 检查房间是否为私密房间
     */
    public boolean isPrivateRoom() {
        return Boolean.TRUE.equals(isPrivate);
    }

    /**
     * 检查指定用户是否为房主
     */
    public boolean isOwner(Long userId) {
        return ownerId != null && ownerId.equals(userId);
    }

    /**
     * 检查是否可以开始游戏（至少2人）
     */
    public boolean canStartGame() {
        return roomStatus == RoomStatus.WAITING
               && currentPlayers >= 2
               && currentPlayers <= maxPlayers;
    }

    /**
     * 检查房间是否已满
     */
    public boolean isFull() {
        return currentPlayers >= maxPlayers;
    }

    /**
     * 获取空余位置数量
     */
    public Integer getAvailableSlots() {
        return Math.max(0, maxPlayers - currentPlayers);
    }

    /**
     * 更新玩家数量
     */
    public void updatePlayerCount(int newCount) {
        this.currentPlayers = Math.max(0, Math.min(newCount, maxPlayers));
    }
}