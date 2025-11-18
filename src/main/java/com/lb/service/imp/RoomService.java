package com.lb.service.imp;

import com.lb.dto.resp.RoomResponse;
import com.lb.entity.room.Room;
import com.lb.manager.RoomManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * 房间服务层
 * 职责：处理房间相关的业务逻辑
 */
@Slf4j
@Service
public class RoomService {

    @Autowired
    private RoomManager roomManager;

    /**
     * 创建房间
     *
     * @param ownerId 房主ID
     * @param roomName 房间名称
     * @param gameMode 游戏模式
     * @param maxPlayers 最大玩家数量
     * @return 创建的房间
     */
    public Room createRoom(Long ownerId, String roomName, Room.GameMode gameMode, Integer maxPlayers) {
        try {
            // 参数验证
            if (roomName == null || roomName.trim().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "房间名称不能为空");
            }
            if (maxPlayers == null || maxPlayers < 2 || maxPlayers > 4) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "最大玩家数量必须在2-4之间");
            }
            if (gameMode == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "游戏模式不能为空");
            }

            // 调用RoomManager创建房间
            return roomManager.createRoom(ownerId, roomName, gameMode, maxPlayers);

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("创建房间失败：ownerId={}, roomName={}, error={}", ownerId, roomName, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "创建房间失败: " + e.getMessage());
        }
    }

    /**
     * 获取所有房间列表（分页）
     *
     * @param current 当前页码，从1开始
     * @param size 每页大小
     * @return 分页房间列表响应
     */
    public RoomResponse getAllRooms(int current, int size) {
        try {
            // 参数验证
            if (current < 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "页码必须大于0");
            }
            if (size < 1 || size > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "每页大小必须在1-100之间");
            }

            // 获取所有活跃房间列表
            List<Room> allRooms = roomManager.getActiveRoomList();
            return paginateRooms(allRooms, current, size);

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("获取房间列表失败：current={}, size={}, error={}", current, size, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "获取房间列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取可加入的房间列表（分页）
     *
     * @param current 当前页码，从1开始
     * @param size 每页大小
     * @return 分页可加入房间列表响应
     */
    public RoomResponse getAvailableRooms(int current, int size) {
        try {
            // 参数验证
            if (current < 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "页码必须大于0");
            }
            if (size < 1 || size > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "每页大小必须在1-100之间");
            }

            // 获取可加入的房间列表
            List<Room> availableRooms = roomManager.getAvailableRoomList();
            return paginateRooms(availableRooms, current, size);

        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.error("获取可加入房间列表失败：current={}, size={}, error={}", current, size, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "获取可加入房间列表失败: " + e.getMessage());
        }
    }

    /**
     * 房间列表分页处理
     *
     * @param rooms 房间列表
     * @param current 当前页码
     * @param size 每页大小
     * @return 分页响应
     */
    private RoomResponse paginateRooms(List<Room> rooms, int current, int size) {
        int total = rooms.size();

        // 分页处理
        int fromIndex = (current - 1) * size;
        int toIndex = Math.min(fromIndex + size, total);

        List<Room> pagedRooms;
        if (fromIndex >= total) {
            // 如果起始索引超出总数，返回空列表
            pagedRooms = List.of();
        } else {
            pagedRooms = rooms.subList(fromIndex, toIndex);
        }

        // 构建响应数据
        RoomResponse response = new RoomResponse();
        response.setRooms(pagedRooms);
        response.setCurrent(current);
        response.setSize(size);
        response.setTotal(total);

        return response;
    }
}
