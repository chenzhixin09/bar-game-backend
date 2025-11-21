package com.lb.message.enums;

import lombok.Getter;
import lombok.Setter;

@Getter
public enum CmdType {
    // --------------- 大厅模块 ---------------
    ONLINE_LIST("请求在线人员列表"),
    USER_ONLINE_PUSH("用户上线推送"),
    USER_OFFLINE_PUSH("用户下线推送"),

    // --------------- 房间模块 ---------------

    ROOM_JOIN("加入房间"),

    ROOM_LEAVE("离开房间"),
    ROOM_CHAT("房间聊天"),
    // 推送型（后端→前端：保留 PUSH 后缀）
    ROOM_CHAT_PUSH("房间聊天广播"),
    ROOM_MEMBERS_PUSH("房间成员变动推送"),
    ROOM_STATE_PUSH("房间状态变动推送"),

    // --------------- 语音聊天 ---------------
    VOICE_READY("用户开启语音"),  // 用户开启语音
    VOICE_DISABLE("用户关闭语音"),   // 用户关闭语音
    VOICE_OFFER("发送SDP Offer"),     // 发送SDP Offer
    VOICE_ANSWER("发送SDP Answer"),    // 发送SDP Answer
    VOICE_CANDIDATE("发送ICE候选"),  // 发送ICE候选

    // --------------- 游戏模块 ---------------
    // 请求型（前端→后端：动作命名，无后缀）
    GAME_START("游戏开始"),
    GAME_ACTION("玩家操作"),
    // 推送型（后端→前端：保留 PUSH 后缀）
    GAME_START_PUSH("游戏开始广播"),
    GAME_STATE_SYNC_PUSH("游戏状态同步"),
    GAME_OVER_PUSH("游戏结束广播");

    private final String desc;

    CmdType(String desc) {
        this.desc = desc;
    }

    // （可选）添加 getDesc 方法，方便日志打印/文档生成
    public String getDesc() {
        return desc;
    }
}
