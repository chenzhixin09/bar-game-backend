package com.lb.entity.room;

import com.baomidou.mybatisplus.annotation.*;
import com.lb.util.SpringContextHolder;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 统一玩家实体类
 * 职责：管理玩家在大厅、房间、游戏中的所有状态
 * 状态流转：ONLINE -> IN_ROOM -> PLAYING -> FINISHED -> ONLINE
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("player")
public class Player {

    /**
     * 玩家ID - 主键
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 关联的用户ID - 外键
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 用户名 - 冗余存储，避免频繁查询数据库
     */
    @TableField("username")
    private String username;

    private String NickName;

    /**
     * 游戏会话ID - 可选，当玩家在游戏中时设置
     */
    @TableField("session_id")
    private Long sessionId;

    /**
     * 玩家当前状态 - 核心状态字段
     */
    @TableField("player_status")
    private PlayerStatus playerStatus;

    /**
     * 玩家位置类型 - 标识玩家当前所处的位置
     */
    @TableField("location_type")
    private LocationType locationType;

    /**
     * 玩家在游戏中的角色（仅前端渲染模型不同，其他逻辑相同）
     */
    @TableField("player_role")
    private PlayerRole playerRole;

    /**
     * 座位号 - 1-4号座位，-1表示未分配
     */
    @TableField("seat_number")
    private Integer seatNumber;

    /**
     * 是否为房主
     */
    @TableField("is_owner")
    private Boolean isOwner;

    /**
     * 是否准备就绪（房间中状态）
     */
    @TableField("is_ready")
    private Boolean isReady;

    /**
     * 网络连接状态
     */
    @TableField("connection_status")
    private ConnectionStatus connectionStatus;

    /**
     * 是否存活（游戏进行中状态）
     */
    @TableField("is_alive")
    private Boolean isAlive;

    /**
     * 当前得分
     */
    @TableField("score")
    private Integer score;

    /**
     * 胜利次数
     */
    @TableField("win_count")
    private Integer winCount;

    /**
     * 失败次数
     */
    @TableField("lose_count")
    private Integer loseCount;

    /**
     * 手牌数据 - JSON格式存储玩家的手牌信息
     */
    @TableField("hand_cards")
    private String handCards;

    /**
     * 游戏动作记录 - JSON格式存储玩家的操作历史
     */
    @TableField("action_history")
    private String actionHistory;

    /**
     * 扩展数据 - JSON格式存储玩家在房间内的额外信息
     */
    @TableField("player_data")
    private String playerData;

    /**
     * 最后活跃时间 - 用于心跳检测
     */
    @TableField("last_active_time")
    private LocalDateTime lastActiveTime;

    /**
     * 加入房间时间
     */
    @TableField("join_time")
    private LocalDateTime joinTime;

    /**
     * 最后行动时间（游戏中）
     */
    @TableField("last_action_time")
    private LocalDateTime lastActionTime;

    /**
     * 临时标记 - 游戏过程中的临时状态
     */
    @TableField("temp_flag")
    private Integer tempFlag;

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
     * 玩家状态枚举
     */
    public enum PlayerStatus {
        ONLINE(1, "在线"),             // 在大厅中，可加入房间
        IN_ROOM(2, "在房间中"),         // 已加入房间，未开始游戏
        READY(3, "已准备"),             // 在房间中，已准备
        PLAYING(4, "游戏中"),           // 游戏进行中
        OFFLINE(5, "离线"),             // 断线离线
        SPECTATING(6, "观战中");        // 观战模式（预留）

        private final Integer code;
        private final String description;

        PlayerStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static PlayerStatus fromCode(Integer code) {
            for (PlayerStatus status : values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("Unknown player status code: " + code);
        }
    }

    /**
     * 位置类型枚举 - 标识玩家当前所处的位置
     */
    public enum LocationType {
        LOBBY(1, "大厅"),              // 在游戏大厅
        ROOM(2, "房间"),               // 在游戏房间
        GAME(3, "游戏中");             // 在游戏进行中

        private final Integer code;
        private final String description;

        LocationType(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static LocationType fromCode(Integer code) {
            for (LocationType type : values()) {
                if (type.code.equals(code)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown location type code: " + code);
        }
    }

    /**
     * 网络连接状态枚举
     */
    public enum ConnectionStatus {
        CONNECTED(1, "已连接"),     // 正常连接
        DISCONNECTED(2, "已断开"),  // 网络断开
        RECONNECTING(3, "重连中");  // 正在重连

        private final Integer code;
        private final String description;

        ConnectionStatus(Integer code, String description) {
            this.code = code;
            this.description = description;
        }

        public Integer getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }

        public static ConnectionStatus fromCode(Integer code) {
            for (ConnectionStatus status : values()) {
                if (status.code.equals(code)) {
                    return status;
                }
            }
            throw new IllegalArgumentException("Unknown connection status code: " + code);
        }
    }

    /**
     * 玩家角色枚举
     * 注意：这些角色仅在前端渲染模型上有区别，游戏逻辑完全相同
     */
    public enum PlayerRole {
        PIG(1, "猪", "pig"),           // 猪角色
        DOG(2, "狗", "dog"),           // 狗角色
        FOX(3, "狐狸", "fox"),         // 狐狸角色
        RABBIT(4, "兔子", "rabbit");   // 兔子角色

        private final Integer code;
        private final String name;
        private final String modelKey; // 前端模型标识符

        PlayerRole(Integer code, String name, String modelKey) {
            this.code = code;
            this.name = name;
            this.modelKey = modelKey;
        }

        public Integer getCode() {
            return code;
        }

        public String getName() {
            return name;
        }

        public String getModelKey() {
            return modelKey;
        }

        public static PlayerRole fromCode(Integer code) {
            for (PlayerRole role : values()) {
                if (role.code.equals(code)) {
                    return role;
                }
            }
            throw new IllegalArgumentException("Unknown player role code: " + code);
        }

        /**
         * 随机分配一个角色
         */
        public static PlayerRole randomRole() {
            PlayerRole[] roles = values();
            return roles[(int) (Math.random() * roles.length)];
        }
    }

    // ==================== 状态检查方法 ====================

    /**
     * 检查玩家是否在线
     */
    public boolean isOnline() {
        return connectionStatus == ConnectionStatus.CONNECTED && playerStatus != PlayerStatus.OFFLINE;
    }

    /**
     * 检查玩家是否在大厅中
     */
    public boolean isInLobby() {
        return locationType == LocationType.LOBBY && playerStatus == PlayerStatus.ONLINE;
    }

    /**
     * 检查玩家是否在房间中
     */
    public boolean isInRoom() {
        if (locationType != LocationType.ROOM) {
            return false;
        }

        // 通过RoomManager查询玩家是否在房间中
        try {
            return SpringContextHolder.getRoomManager().isPlayerInRoom(userId);
        } catch (Exception e) {
            // 如果SpringContextHolder未初始化，返回false
            return false;
        }
    }

    /**
     * 检查玩家是否在游戏中
     */
    public boolean isInGame() {
        return locationType == LocationType.GAME && sessionId != null && playerStatus == PlayerStatus.PLAYING;
    }

    /**
     * 检查玩家是否已准备
     */
    public boolean isPrepared() {
        return Boolean.TRUE.equals(isReady) && playerStatus == PlayerStatus.READY;
    }

    /**
     * 检查玩家是否为房主
     */
    public boolean isRoomOwner() {
        return Boolean.TRUE.equals(isOwner);
    }

    /**
     * 检查玩家是否存活
     */
    public boolean isAlive() {
        return Boolean.TRUE.equals(isAlive);
    }

    /**
     * 检查玩家是否有座位
     */
    public boolean hasSeat() {
        return seatNumber != null && seatNumber > 0;
    }

    /**
     * 检查玩家是否可以开始游戏
     */
    public boolean canStartGame() {
        return isOnline() && isPrepared() && isInRoom();
    }

    /**
     * 检查玩家是否超时（超过5分钟未活跃）
     */
    public boolean isTimeout() {
        if (lastActiveTime == null) {
            return true;
        }
        return lastActiveTime.isBefore(LocalDateTime.now().minusMinutes(5));
    }

    // ==================== 状态变更方法 ====================

    /**
     * 玩家进入大厅
     */
    public void enterLobby() {
        this.locationType = LocationType.LOBBY;
        this.playerStatus = PlayerStatus.ONLINE;
        this.connectionStatus = ConnectionStatus.CONNECTED;
        this.sessionId = null;
        this.isReady = false;
        this.isOwner = false;
        this.seatNumber = -1;
        this.updateLastActiveTime();
    }

    /**
     * 玩家加入房间
     */
    public void joinRoom(Long roomId) {
        this.locationType = LocationType.ROOM;
        this.playerStatus = PlayerStatus.IN_ROOM;
        this.isReady = false;
        this.joinTime = LocalDateTime.now();
        this.updateLastActiveTime();
    }

    /**
     * 玩家离开房间
     */
    public void leaveRoom() {
        this.locationType = LocationType.LOBBY;
        this.playerStatus = PlayerStatus.ONLINE;
        this.sessionId = null;
        this.isReady = false;
        this.isOwner = false;
        this.seatNumber = -1;
        this.updateLastActiveTime();
    }

    /**
     * 玩家准备
     */
    public void ready() {
        if (isInRoom()) {
            this.playerStatus = PlayerStatus.READY;
            this.isReady = true;
            this.updateLastActiveTime();
        }
    }

    /**
     * 玩家取消准备
     */
    public void unready() {
        if (isInRoom()) {
            this.playerStatus = PlayerStatus.IN_ROOM;
            this.isReady = false;
            this.updateLastActiveTime();
        }
    }

    /**
     * 开始游戏
     */
    public void startGame(Long sessionId, int seatNumber) {
        this.locationType = LocationType.GAME;
        this.playerStatus = PlayerStatus.PLAYING;
        this.sessionId = sessionId;
        this.seatNumber = seatNumber;
        this.playerRole = PlayerRole.randomRole();
        this.isAlive = true;
        this.lastActionTime = LocalDateTime.now();
        this.updateLastActiveTime();
    }

    /**
     * 结束游戏
     */
    public void endGame(boolean isWinner) {
        this.locationType = LocationType.ROOM;
        this.playerStatus = PlayerStatus.IN_ROOM;
        this.sessionId = null;

        if (isWinner) {
            this.winCount = (this.winCount == null ? 0 : this.winCount) + 1;
            this.score = (this.score == null ? 0 : this.score) + 100;
        } else {
            this.loseCount = (this.loseCount == null ? 0 : this.loseCount) + 1;
        }

        this.updateLastActiveTime();
    }

    /**
     * 设置为离线状态
     */
    public void setOffline() {
        this.connectionStatus = ConnectionStatus.DISCONNECTED;
        this.playerStatus = PlayerStatus.OFFLINE;
    }

    /**
     * 设置为在线状态
     */
    public void setOnline() {
        this.connectionStatus = ConnectionStatus.CONNECTED;
        if (this.playerStatus == PlayerStatus.OFFLINE) {
            this.playerStatus = PlayerStatus.ONLINE;
            this.locationType = LocationType.LOBBY;
        }
        this.updateLastActiveTime();
    }

    /**
     * 淘汰玩家
     */
    public void eliminate() {
        this.isAlive = false;
        this.loseCount = (this.loseCount == null ? 0 : this.loseCount) + 1;
    }

    /**
     * 记录玩家行动
     */
    public void recordAction() {
        this.lastActionTime = LocalDateTime.now();
        this.updateLastActiveTime();
    }

    /**
     * 更新最后活跃时间
     */
    public void updateLastActiveTime() {
        this.lastActiveTime = LocalDateTime.now();
    }

    /**
     * 分配座位
     */
    public void assignSeat(int seatNumber) {
        this.seatNumber = seatNumber;
        this.updateLastActiveTime();
    }

    /**
     * 设置为房主
     */
    public void setAsOwner(boolean isOwner) {
        this.isOwner = isOwner;
        this.updateLastActiveTime();
    }

    /**
     * 增加得分
     */
    public void addScore(int points) {
        this.score = (this.score == null ? 0 : this.score) + points;
    }

    /**
     * 获取胜率
     */
    public double getWinRate() {
        int totalGames = (winCount == null ? 0 : winCount) + (loseCount == null ? 0 : loseCount);
        if (totalGames == 0) {
            return 0.0;
        }
        return (double) (winCount == null ? 0 : winCount) / totalGames;
    }

    /**
     * 获取角色模型信息（提供给前端）
     */
    public String getRoleModelInfo() {
        if (playerRole == null) {
            return null;
        }
        return String.format("{\"role\":\"%s\",\"name\":\"%s\",\"model\":\"%s\"}",
                           playerRole.name(), playerRole.getName(), playerRole.getModelKey());
    }

    /**
     * 获取玩家当前位置描述
     */
    public String getLocationDescription() {
        if (locationType == null) {
            return "未知";
        }
        return locationType.getDescription();
    }

    /**
     * 获取玩家状态描述
     */
    public String getStatusDescription() {
        if (playerStatus == null) {
            return "未知";
        }
        return playerStatus.getDescription();
    }

    /**
     * 获取玩家所在的房间ID
     * 通过RoomManager查询，确保数据一致性
     *
     * @return 房间ID，如果玩家不在房间中则返回null
     */
    public Long getRoomId() {
        try {
            return SpringContextHolder.getRoomManager().getPlayerRoomId(userId);
        } catch (Exception e) {
            // 如果SpringContextHolder未初始化，返回null
            return null;
        }
    }
}