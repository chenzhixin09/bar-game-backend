package com.lb.entity.game;

import java.util.Random;

public class Revolver {
    private final boolean[] chambers = new boolean[6];
    private int currentIndex = 0;

    public Revolver() {
        // 随机一个槽位放子弹
        int bulletPos = new Random().nextInt(6);
        chambers[bulletPos] = true;
    }

    /** 玩家开枪 */
    public boolean fire() {
        boolean isHit = chambers[currentIndex];
        currentIndex = (currentIndex + 1) % 6;
        return isHit;
    }
}

