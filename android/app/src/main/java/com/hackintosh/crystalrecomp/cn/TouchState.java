package com.hackintosh.crystalrecomp.cn;

import java.util.HashMap;
import java.util.Map;

/**
 * 多点触控状态机：热区命中、优先级、引用计数、slop 阈值。
 * 零 Android 依赖，可在纯 JVM 下编译测试。
 * 下标即按钮 id：0=UP, 1=DOWN, 2=LEFT, 3=RIGHT, 4=A, 5=B, 6=START, 7=SELECT, 8=R2, 9=R2L。
 */
public class TouchState {

    /** 命中优先级：A, B, R2, R2L, START, SELECT, UP, DOWN, LEFT, RIGHT（高优先级先测）。全分支唯一一份。 */
    public static final int[] PRIORITY = {4, 5, 8, 9, 6, 7, 0, 1, 2, 3};

    private final ButtonsLayout.Box[] boxes;
    private final int[] holdCount = new int[10];
    private final Map<Integer, Integer> pointerToButton = new HashMap<Integer, Integer>();
    private float slopPx = 0f;

    public TouchState(ButtonsLayout.Box[] boxes) {
        this.boxes = boxes;
    }

    public void setSlopPx(float slopPx) {
        this.slopPx = slopPx;
    }

    /** 命中则记录指针并计数 +1，返回按钮 id；未命中返回 -1。 */
    public int down(int pointerId, float x, float y) {
        int id = hit(x, y);
        if (id < 0) {
            return -1;
        }
        Integer old = pointerToButton.remove(pointerId);
        if (old != null) {
            holdCount[old.intValue()]--;
        }
        holdCount[id]++;
        pointerToButton.put(pointerId, id);
        return id;
    }

    /**
     * 本键命中框再外扩 slopPx 内保持；超出后在全部按钮里按优先级重新命中，
     * 返回新按钮 id（-1 表示无）。调用方负责对旧键发 keyup（仅当计数归零）。
     */
    public int move(int pointerId, float x, float y) {
        Integer cur = pointerToButton.get(pointerId);
        if (cur == null) {
            return -1;
        }
        int curId = cur.intValue();
        ButtonsLayout.Box curBox = boxes[curId];
        if (curBox.contains(x, y, curBox.radius * 0.12f + slopPx)) {
            return curId;
        }
        int newId = hit(x, y);
        holdCount[curId]--;
        if (newId >= 0) {
            holdCount[newId]++;
            pointerToButton.put(pointerId, newId);
        } else {
            pointerToButton.remove(pointerId);
        }
        return newId;
    }

    /** 计数减一，归零时返回该按钮；否则返回 -1。 */
    public int up(int pointerId) {
        Integer cur = pointerToButton.remove(pointerId);
        if (cur == null) {
            return -1;
        }
        int id = cur.intValue();
        holdCount[id]--;
        return holdCount[id] == 0 ? id : -1;
    }

    /** 清空所有指针，返回所有计数归零的按钮（每键一次，按 id 升序）。 */
    public int[] cancelAll() {
        int size = 0;
        for (int i = 0; i < holdCount.length; i++) {
            if (holdCount[i] > 0) {
                size++;
            }
        }
        int[] released = new int[size];
        int k = 0;
        for (int i = 0; i < holdCount.length; i++) {
            if (holdCount[i] > 0) {
                released[k++] = i;
                holdCount[i] = 0;
            }
        }
        pointerToButton.clear();
        return released;
    }

    /** 按位表示当前是否按住。 */
    public int pressedMask() {
        int mask = 0;
        for (int i = 0; i < holdCount.length; i++) {
            if (holdCount[i] > 0) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    private int hit(float x, float y) {
        for (int i = 0; i < PRIORITY.length; i++) {
            int id = PRIORITY[i];
            ButtonsLayout.Box box = boxes[id];
            if (box.contains(x, y, box.radius * 0.12f)) {
                return id;
            }
        }
        return -1;
    }
}
