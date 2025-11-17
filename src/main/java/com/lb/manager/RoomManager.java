package com.lb.manager;

import com.lb.entity.room.GameRoom;
import com.lb.entity.room.Player;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

/**
 * 房间管理器
 * 职责：管理游戏房间的创建、加入、离开、解散等核心功能
 * 与ConnectionManager协作：ConnectionManager管理连接，RoomManager管理房间业务逻辑
 *
 * @author LiarBar
 * @version 1.0
 */
@Slf4j
@Component
public class RoomManager {

    // ==================== 核心数据结构 ====================

    // 活跃房间存储：房间ID -> 房间信息
    private final Map<Long, GameRoom> activeRooms = new ConcurrentHashMap<>();

    // 房间编号映射：房间编号 -> 房间ID（用于玩家通过编号加入）
    private final Map<String, Long> roomCodeToId = new ConcurrentHashMap<>();

    // 房间成员管理：房间ID -> 玩家ID集合
    private final Map<Long, Set<Long>> roomMembers = new ConcurrentHashMap<>();

    // 玩家位置追踪：玩家ID -> 房间ID（快速查找玩家所在房间）
    private final Map<Long, Long> playerRoomMap = new ConcurrentHashMap<>();

    // 房间ID生成器
    private final RandomGenerator randomGenerator = RandomGenerator.getDefault();
    private long roomIdSequence = 1000; // 起始房间ID

    // ==================== 房间创建相关 ====================

    /**
     * 创建新房间
     *
     * @param owner 房主信息
     * @param roomName 房间名称
     * @param gameMode 游戏模式
     * @param maxPlayers 最大玩家数量
     * @return 创建的房间信息
     */
    public GameRoom createRoom(Player owner, String roomName, GameRoom.GameMode gameMode, Integer maxPlayers) {
        try {
            // 1. 检查房主是否已在其他房间
            if (isPlayerInRoom(owner.getUserId())) {
                log.warn("创建房间失败：玩家已在其他房间中，playerId={}", owner.getUserId());
                throw new IllegalStateException("玩家已在其他房间中，无法创建新房间");
            }

            // 2. 生成房间ID和房间编号
            Long roomId = generateRoomId();
            String roomCode = generateRoomCode();

            // 3. 创建房间对象
            GameRoom room = new GameRoom();
            room.setId(roomId);
            room.setRoomCode(roomCode);
            room.setRoomName(roomName);
            room.setOwnerId(owner.getUserId());
            room.setGameMode(gameMode);
            room.setRoomStatus(GameRoom.RoomStatus.WAITING);
            room.setMaxPlayers(maxPlayers != null ? maxPlayers : gameMode.getDefaultMaxPlayers());
            room.setCurrentPlayers(0);
            room.setIsPrivate(false);
            room.setCreatedAt(LocalDateTime.now());
            room.setUpdatedAt(LocalDateTime.now());

            // 4. 房主加入房间
            Set<Long> members = new HashSet<>();
            members.add(owner.getUserId());

            // 5. 更新内存数据结构
            activeRooms.put(roomId, room);
            roomCodeToId.put(roomCode, roomId);
            roomMembers.put(roomId, members);
            playerRoomMap.put(owner.getUserId(), roomId);

            // 6. 更新房间玩家数量
            room.setCurrentPlayers(1);

            log.info("创建房间成功：roomId={}, roomCode={}, roomName={}, owner={}",
                    roomId, roomCode, roomName, owner.getUsername());

            return room;

        } catch (Exception e) {
            log.error("创建房间失败：ownerId={}, roomName={}, error={}",
                    owner.getUserId(), roomName, e.getMessage(), e);
            throw new RuntimeException("创建房间失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解散房间
     *
     * @param roomId 房间ID
     * @param requesterId 请求者ID（用于权限验证）
     */
    public void dismissRoom(Long roomId, Long requesterId) {
        try {
            GameRoom room = activeRooms.get(roomId);
            if (room == null) {
                log.warn("解散房间失败：房间不存在，roomId={}", roomId);
                throw new IllegalArgumentException("房间不存在");
            }

            // 检查权限（只有房主可以解散房间）
            if (!room.isOwner(requesterId)) {
                log.warn("解散房间失败：无权限，roomId={}, requesterId={}, ownerId={}",
                        roomId, requesterId, room.getOwnerId());
                throw new IllegalStateException("只有房主可以解散房间");
            }

            // 清理所有成员
            Set<Long> members = roomMembers.get(roomId);
            if (members != null) {
                for (Long memberId : members) {
                    playerRoomMap.remove(memberId);
                }
                roomMembers.remove(roomId);
            }

            // 清理房间信息
            String roomCode = room.getRoomCode();
            activeRooms.remove(roomId);
            roomCodeToId.remove(roomCode);

            log.info("解散房间成功：roomId={}, roomCode={}, requesterId={}", roomId, roomCode, requesterId);

        } catch (Exception e) {
            log.error("解散房间失败：roomId={}, requesterId={}, error={}", roomId, requesterId, e.getMessage(), e);
            throw new RuntimeException("解散房间失败: " + e.getMessage(), e);
        }
    }

    // ==================== 房间加入相关 ====================

    /**
     * 玩家加入房间
     *
     * @param player 加入的玩家
     * @param roomCode 房间编号
     * @return 加入后的房间信息
     */
    public GameRoom joinRoom(Player player, String roomCode) {
        try {
            // 1. 检查玩家是否已在其他房间
            if (isPlayerInRoom(player.getUserId())) {
                log.warn("加入房间失败：玩家已在其他房间，playerId={}", player.getUserId());
                throw new IllegalStateException("玩家已在其他房间中");
            }

            // 2. 通过房间编号查找房间
            Long roomId = roomCodeToId.get(roomCode);
            if (roomId == null) {
                log.warn("加入房间失败：房间编号不存在，roomCode={}", roomCode);
                throw new IllegalArgumentException("房间编号不存在");
            }

            GameRoom room = activeRooms.get(roomId);
            if (room == null) {
                log.warn("加入房间失败：房间不存在，roomId={}", roomId);
                throw new IllegalArgumentException("房间不存在");
            }

            // 3. 检查房间是否可以加入
            if (!room.canJoin()) {
                log.warn("加入房间失败：房间状态不允许加入，roomId={}, status={}, current={}, max={}",
                        roomId, room.getRoomStatus(), room.getCurrentPlayers(), room.getMaxPlayers());
                throw new IllegalStateException("房间当前状态不允许加入");
            }

            // 4. 加入房间
            Set<Long> members = roomMembers.get(roomId);
            if (members == null) {
                members = new HashSet<>();
                roomMembers.put(roomId, members);
            }
            members.add(player.getUserId());
            playerRoomMap.put(player.getUserId(), roomId);

            // 5. 更新房间玩家数量
            room.setCurrentPlayers(members.size());
            room.setUpdatedAt(LocalDateTime.now());

            log.info("加入房间成功：playerId={}, roomId={}, roomCode={}, currentPlayers={}",
                    player.getUserId(), roomId, roomCode, room.getCurrentPlayers());

            return room;

        } catch (Exception e) {
            log.error("加入房间失败：playerId={}, roomCode={}, error={}",
                    player.getUserId(), roomCode, e.getMessage(), e);
            throw new RuntimeException("加入房间失败: " + e.getMessage(), e);
        }
    }

    /**
     * 玩家离开房间
     *
     * @param playerId 玩家ID
     * @return 玩家离开的房间信息，如果玩家不在任何房间则返回null
     */
    public GameRoom leaveRoom(Long playerId) {
        try {
            Long roomId = playerRoomMap.get(playerId);
            if (roomId == null) {
                log.debug("离开房间：玩家不在任何房间中，playerId={}", playerId);
                return null;
            }

            GameRoom room = activeRooms.get(roomId);
            if (room == null) {
                log.warn("离开房间：房间不存在，roomId={}, playerId={}", roomId, playerId);
                playerRoomMap.remove(playerId);
                return null;
            }

            // 从房间成员列表中移除
            Set<Long> members = roomMembers.get(roomId);
            if (members != null) {
                members.remove(playerId);

                // 如果房间为空，自动解散
                if (members.isEmpty()) {
                    log.info("房间无成员，自动解散：roomId={}, roomCode={}", roomId, room.getRoomCode());
                    dismissRoom(roomId, room.getOwnerId()); // 房主离开且房间为空，自动解散
                    return room;
                }

                // 如果离开的是房主，转让给下一个玩家
                if (room.isOwner(playerId) && !members.isEmpty()) {
                    Long newOwnerId = members.iterator().next();
                    room.setOwnerId(newOwnerId);
                    log.info("房主离开，转让房主：roomId={}, oldOwner={}, newOwner={}",
                            roomId, playerId, newOwnerId);
                }
            }

            // 清理玩家位置信息
            playerRoomMap.remove(playerId);

            // 更新房间玩家数量和状态
            room.setCurrentPlayers(members != null ? members.size() : 0);
            room.setUpdatedAt(LocalDateTime.now());

            log.info("离开房间成功：playerId={}, roomId={}, roomCode={}, currentPlayers={}",
                    playerId, roomId, room.getRoomCode(), room.getCurrentPlayers());

            return room;

        } catch (Exception e) {
            log.error("离开房间失败：playerId={}, error={}", playerId, e.getMessage(), e);
            throw new RuntimeException("离开房间失败: " + e.getMessage(), e);
        }
    }

    // ==================== 查询相关 ====================

    /**
     * 获取房间信息
     *
     * @param roomId 房间ID
     * @return 房间信息，如果不存在则返回null
     */
    public GameRoom getRoomInfo(Long roomId) {
        return activeRooms.get(roomId);
    }

    /**
     * 通过房间编号获取房间信息
     *
     * @param roomCode 房间编号
     * @return 房间信息，如果不存在则返回null
     */
    public GameRoom getRoomInfoByCode(String roomCode) {
        Long roomId = roomCodeToId.get(roomCode);
        return roomId != null ? activeRooms.get(roomId) : null;
    }

    /**
     * 获取所有活跃房间列表
     *
     * @return 房间列表
     */
    public List<GameRoom> getActiveRoomList() {
        return new ArrayList<>(activeRooms.values());
    }

    /**
     * 获取可加入的房间列表（等待中且未满）
     *
     * @return 可加入的房间列表
     */
    public List<GameRoom> getAvailableRoomList() {
        return activeRooms.values().stream()
                .filter(GameRoom::canJoin)
                .toList();
    }

    /**
     * 获取房间成员列表
     *
     * @param roomId 房间ID
     * @return 房间成员ID集合
     */
    public Set<Long> getRoomMembers(Long roomId) {
        Set<Long> members = roomMembers.get(roomId);
        return members != null ? new HashSet<>(members) : new HashSet<>();
    }

    /**
     * 检查玩家是否在房间中
     *
     * @param playerId 玩家ID
     * @return true表示在房间中，false表示不在
     */
    public boolean isPlayerInRoom(Long playerId) {
        return playerRoomMap.containsKey(playerId);
    }

    /**
     * 获取玩家所在的房间ID
     *
     * @param playerId 玩家ID
     * @return 房间ID，如果不在房间中则返回null
     */
    public Long getPlayerRoomId(Long playerId) {
        return playerRoomMap.get(playerId);
    }

    /**
     * 获取房间数量统计
     *
     * @return 包含总房间数、活跃房间数、在线玩家数的统计信息
     */
    public Map<String, Object> getRoomStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalRooms", activeRooms.size());
        stats.put("waitingRooms", activeRooms.values().stream()
                .filter(room -> room.getRoomStatus() == GameRoom.RoomStatus.WAITING)
                .count());
        stats.put("playingRooms", activeRooms.values().stream()
                .filter(room -> room.getRoomStatus() == GameRoom.RoomStatus.PLAYING)
                .count());
        stats.put("totalPlayersInRooms", playerRoomMap.size());
        return stats;
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 生成唯一的房间ID
     */
    private Long generateRoomId() {
        return ++roomIdSequence;
    }

    /**
     * 生成6位房间编号
     */
    private String generateRoomCode() {
        String code;
        do {
            code = String.format("%06d", randomGenerator.nextInt(1000000));
        } while (roomCodeToId.containsKey(code));
        return code;
    }
}