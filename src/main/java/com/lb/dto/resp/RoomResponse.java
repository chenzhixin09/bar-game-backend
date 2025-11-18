package com.lb.dto.resp;


import com.lb.entity.room.Room;
import lombok.Data;

import java.util.List;

@Data
public class RoomResponse {

    List<Room> rooms;

    int size;

    int current;

    int total;
}
