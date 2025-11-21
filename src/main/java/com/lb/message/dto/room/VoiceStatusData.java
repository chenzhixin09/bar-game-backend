package com.lb.message.dto.room;

import lombok.Data;

@Data
public class VoiceStatusData {
    private Integer roomId;    // 房间ID
    private Integer playerId;  // 玩家ID
    private Boolean enabled;   // 是否开启语音

    // getters and setters
}
