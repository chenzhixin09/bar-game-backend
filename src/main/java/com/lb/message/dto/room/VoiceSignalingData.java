package com.lb.message.dto.room;


import lombok.Data;

@Data
public class VoiceSignalingData {
    private Integer roomId;           // 房间ID
    private Integer fromPlayerId;      // 发送者玩家ID
    private Integer toPlayerId;        // 接收者玩家ID（可选，用于指定接收者）
    private String sdp;                // SDP信息（JSON字符串）
    private String candidate;          // ICE候选（JSON字符串）

    // getters and setters
}
