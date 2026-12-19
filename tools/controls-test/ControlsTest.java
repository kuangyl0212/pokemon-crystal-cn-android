package com.hackintosh.crystalrecomp.cn;

public class ControlsTest {

    private static final String DEF_STR =
            "v1|g:0,0|s:1000|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";

    private static void close(float a, float b, String what) {
        assert Math.abs(a - b) <= 0.01f : what + ": " + a + " != " + b;
    }

    public static void main(String[] args) {
        testDefaultGeometry();
        testScale();
        testGroupShift();
        testDpadShift();
        testSerialize();
        testBoxContains();
        testTouchCornerHit();
        testTouchPriority();
        testTouchMultiFingerCount();
        testTouchMoveSlop();
        testTouchCancelAll();
        testTouchUnknownPointer();
        testEditCycleScale();
        testEditOffsetClamp();
        testEditPxToPermille();
        testEditResetKeepsScale();
        testEditCycleMode();
        testTouchMoveToBlankThenUp();
        testTouchRepeatedDown();
        testSerializeMinimalMode();
        testScaleBoundary();
        testDpadShiftY();
        testAddKeyOffsetDefault();
        testResetControlUnknown();
        testDpadBboxSquare();
        testDpadDefaultGeometry();
        testDpadSquareAcrossScreens();
        testDpadNoClampRegression();
        testDpadArmsEqualAfterOffset();
        testArtDp();
        testArtFaceANormal();
        testArtFaceAPressed();
        testArtFaceB();
        testArtFaceDegenerateBand();
        testArtFaceUnknownControl();
        testArtDpad();
        testArtDpadWedge();
        testArtCrossOutline();
        testPillGeometry();
        testPillScaleAndOffset();
        testPillRectHit();
        testPillPlanShapes();
        testPillDragPersist();
        testR2Geometry();
        testR2HitMask();
        testR2FaceArt();
        testR2DragPersist();
        testR2LayoutRoundTrip();
        testR2LeftGeometry();
        testR2LeftHitMask();
        testR2LeftDragPersist();
        testR2LeftFaceArt();
        System.out.println("ALL PASS");
    }

    // 1. 1620x1080 默认几何：UP 中心 (275.4, 653.4)、半径 66.96；A 中心 (1458, 712.8)
    private static void testDefaultGeometry() {
        ButtonsLayout.Box[] b = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        close(b[0].centerX(), 275.4f, "UP cx");
        close(b[0].centerY(), 653.4f, "UP cy");
        close(b[0].radius, 66.96f, "UP r");
        close(b[4].centerX(), 1458f, "A cx");
        close(b[4].centerY(), 712.8f, "A cy");
    }

    // 2. scale=1500：半径 x1.5，中心不变
    private static void testScale() {
        ButtonsLayout.Box[] d = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        ButtonsLayout.Box[] b = ButtonsLayout
                .load("v1|g:0,0|s:1500|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .boxes(1620, 1080);
        for (int i = 0; i < 9; i++) {
            close(b[i].centerX(), d[i].centerX(), "scale cx");
            close(b[i].centerY(), d[i].centerY(), "scale cy");
            close(b[i].radius, d[i].radius * 1.5f, "scale r");
        }
    }

    // 3. groupDx=50, groupDy=-40：全体平移 (54, -43.2)
    private static void testGroupShift() {
        ButtonsLayout.Box[] d = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        ButtonsLayout.Box[] b = ButtonsLayout
                .load("v1|g:50,-40|s:1000|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .boxes(1620, 1080);
        for (int i = 0; i < 9; i++) {
            close(b[i].centerX(), d[i].centerX() + 54f, "group dx");
            close(b[i].centerY(), d[i].centerY() - 43.2f, "group dy");
        }
    }

    // 4. dpadDx=30：只平移十字四键，A/B/START/SELECT 不动
    private static void testDpadShift() {
        ButtonsLayout.Box[] d = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        ButtonsLayout.Box[] b = ButtonsLayout
                .load("v1|g:0,0|s:1000|d:30,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .boxes(1620, 1080);
        for (int i = 0; i < 4; i++) {
            close(b[i].centerX(), d[i].centerX() + 32.4f, "dpad dx");
            close(b[i].centerY(), d[i].centerY(), "dpad dy");
        }
        for (int i = 4; i < 9; i++) {
            close(b[i].centerX(), d[i].centerX(), "key cx");
            close(b[i].centerY(), d[i].centerY(), "key cy");
        }
    }

    // 5. 序列化 roundtrip 等值；空串/乱码/缺前缀/s:9999/x:999 回落与钳制
    private static void testSerialize() {
        assert ButtonsLayout.load(DEF_STR).save().equals(DEF_STR);

        String mod = "v1|g:50,-40|s:1250|d:30,-20|A:10,10|B:-5,5|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:1";
        assert ButtonsLayout.load(mod).save().equals(mod);

        assert ButtonsLayout.load("").save().equals(DEF_STR);
        assert ButtonsLayout.load("@@@###").save().equals(DEF_STR);
        assert ButtonsLayout.load(null).save().equals(DEF_STR);
        assert ButtonsLayout
                .load("g:0,0|s:1000|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .save().equals(DEF_STR);

        String odd = "v1|g:999,0|s:9999|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:9|x:999";
        assert ButtonsLayout.load(odd).save()
                .equals("v1|g:300,0|s:1500|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0");

        String neg = "v1|g:0,-999|s:0|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:3";
        assert ButtonsLayout.load(neg).save()
                .equals("v1|g:0,-300|s:1000|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0");

        String oneBad = "v1|g:abc,0|s:1250|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";
        assert ButtonsLayout.load(oneBad).save()
                .equals("v1|g:0,0|s:1250|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0");
    }

    private static void testBoxContains() {
        ButtonsLayout.Box box = new ButtonsLayout.Box(100f, 200f, 300f, 400f, 100f);
        close(box.centerX(), 200f, "box cx");
        close(box.centerY(), 300f, "box cy");
        assert box.contains(200f, 300f, 0f);
        assert !box.contains(90f, 300f, 0f);
        assert box.contains(95f, 300f, 10f);
        assert !box.contains(80f, 300f, 10f);
    }

    // 未使用的盒子放到屏幕外，避免碰巧命中
    private static ButtonsLayout.Box[] emptyBoxes() {
        ButtonsLayout.Box far = new ButtonsLayout.Box(-10000f, -10000f, -9999f, -9999f, 1f);
        ButtonsLayout.Box[] boxes = new ButtonsLayout.Box[10];
        for (int i = 0; i < 10; i++) {
            boxes[i] = far;
        }
        return boxes;
    }

    // 1. 矩形四角内侧命中、外侧不命中（角点比圆形更“方”，这是热区 12% 外扩的目的）
    private static void testTouchCornerHit() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        // A: 外接方框 100..300，半径 100 → pad = 12
        boxes[4] = new ButtonsLayout.Box(100f, 100f, 300f, 300f, 100f);
        TouchState s = new TouchState(boxes);
        // 角落内侧：在 12% 外扩方框内、但在视觉圆外（距中心约 155.6 > 100）
        assert s.down(0, 90f, 90f) == 4;
        // 角落外侧：外扩方框外
        assert s.down(1, 80f, 80f) == -1;
        // 边界恰好落边：contains 含边（inclusive），left - pad = 88
        assert s.down(2, 88f, 200f) == 4;
        assert s.down(3, 87f, 200f) == -1;
        s.cancelAll();
    }

    // 2. 优先级：A > B > R2 > START > SELECT > UP > DOWN > LEFT > RIGHT，人工构造重叠框逐对验证
    private static void testTouchPriority() {
        int[][] pairs = {{4, 5}, {4, 0}, {5, 6}, {8, 6}, {6, 7}, {7, 0}, {0, 1}, {1, 2}, {2, 3}};
        int[] expect = {4, 4, 5, 8, 6, 7, 0, 1, 2};
        for (int k = 0; k < pairs.length; k++) {
            ButtonsLayout.Box[] boxes = emptyBoxes();
            boxes[pairs[k][0]] = new ButtonsLayout.Box(0f, 0f, 200f, 200f, 50f);
            boxes[pairs[k][1]] = new ButtonsLayout.Box(0f, 0f, 200f, 200f, 50f);
            TouchState s = new TouchState(boxes);
            assert s.down(0, 100f, 100f) == expect[k]
                    : "priority " + pairs[k][0] + " vs " + pairs[k][1];
            s.cancelAll();
        }
    }

    // 3. 两指同按 A：计数未归零第一指抬起返回 -1，第二指抬起返回 A；mask 随计数变化
    private static void testTouchMultiFingerCount() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        boxes[4] = new ButtonsLayout.Box(0f, 0f, 200f, 200f, 50f);
        TouchState s = new TouchState(boxes);
        assert s.down(1, 100f, 100f) == 4;
        assert s.down(2, 100f, 100f) == 4;
        assert (s.pressedMask() & (1 << 4)) != 0;
        assert s.up(1) == -1;
        assert (s.pressedMask() & (1 << 4)) != 0;
        assert s.up(2) == 4;
        assert s.pressedMask() == 0;
    }

    // 4. move：默认 slop=0 未出 pad 保持，超出 pad 切到相邻按钮；setSlopPx 后按 pad+slop 判定
    private static void testTouchMoveSlop() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        // A: 0..100，B: 100..200，半径 50 → pad = 6
        boxes[4] = new ButtonsLayout.Box(0f, 0f, 100f, 100f, 50f);
        boxes[5] = new ButtonsLayout.Box(100f, 0f, 200f, 100f, 50f);

        TouchState s = new TouchState(boxes);
        assert s.down(0, 50f, 50f) == 4;
        assert s.move(0, 100f, 50f) == 4;
        assert s.move(0, 107f, 50f) == 5;
        assert s.up(0) == 5;

        TouchState t = new TouchState(boxes);
        t.setSlopPx(30f);
        assert t.down(0, 50f, 50f) == 4;
        assert t.move(0, 107f, 50f) == 4;
        assert t.move(0, 150f, 50f) == 5;
        assert t.up(0) == 5;
    }

    // 5. cancelAll 返回全部已按按钮（每键一次），调用后 mask==0；重复调用返回空
    private static void testTouchCancelAll() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        boxes[4] = new ButtonsLayout.Box(0f, 0f, 200f, 200f, 50f);
        boxes[5] = new ButtonsLayout.Box(300f, 0f, 500f, 200f, 50f);
        boxes[0] = new ButtonsLayout.Box(0f, 300f, 200f, 500f, 50f);
        TouchState s = new TouchState(boxes);
        assert s.down(1, 100f, 100f) == 4;
        assert s.down(2, 400f, 100f) == 5;
        assert s.down(3, 100f, 400f) == 0;
        int[] released = s.cancelAll();
        assert released.length == 3;
        int mask = 0;
        for (int b : released) {
            mask |= 1 << b;
        }
        assert mask == ((1 << 0) | (1 << 4) | (1 << 5));
        assert s.pressedMask() == 0;
        assert s.cancelAll().length == 0;
    }

    // 未知指针：up/move 不抛异常，返回 -1
    private static void testTouchUnknownPointer() {
        TouchState s = new TouchState(emptyBoxes());
        assert s.up(99) == -1;
        assert s.move(99, 0f, 0f) == -1;
    }

    // 编辑态：档位 1000→1250→1500→1000 回环，位置字段不变
    private static void testEditCycleScale() {
        ButtonsLayout l = ButtonsLayout.load(DEF_STR);
        assert l.scale == 1000;
        l.cycleScale();
        assert l.scale == 1250;
        l.cycleScale();
        assert l.scale == 1500;
        l.cycleScale();
        assert l.scale == 1000;
        // 循环档位不动偏移/模式
        assert l.groupDx == 0 && l.groupDy == 0 && l.dpadDx == 0 && l.dpadDy == 0;
        assert l.aDx == 0 && l.bDx == 0 && l.startDx == 0 && l.selectDx == 0;
        assert l.mode == 0;
    }

    // 编辑态：组/十字/单键偏移累加后钳制到 ±300
    private static void testEditOffsetClamp() {
        ButtonsLayout l = ButtonsLayout.load(DEF_STR);

        l.addGroupOffset(200, 0);
        assert l.groupDx == 200;
        l.addGroupOffset(150, 0);
        assert l.groupDx == 300;
        l.addGroupOffset(-150, 0);
        assert l.groupDx == 150;
        l.addGroupOffset(-500, -400);
        assert l.groupDx == -300 && l.groupDy == -300;

        l.addDpadOffset(320, -320);
        assert l.dpadDx == 300 && l.dpadDy == -300;

        l.addKeyOffset(4, 320, 320);
        assert l.aDx == 300 && l.aDy == 300;
        l.addKeyOffset(5, -320, -320);
        assert l.bDx == -300 && l.bDy == -300;
        l.addKeyOffset(6, 300, 0);
        assert l.startDx == 300;
        l.addKeyOffset(7, -300, 0);
        assert l.selectDx == -300;
    }

    // px→千分比：正负方向与四舍五入（Math.round(px*1000/dim)）
    private static void testEditPxToPermille() {
        assert ButtonsLayout.pxToPermille(162f, 1620f) == 100;
        assert ButtonsLayout.pxToPermille(-162f, 1620f) == -100;
        assert ButtonsLayout.pxToPermille(0.4f, 1000f) == 0;
        assert ButtonsLayout.pxToPermille(0.6f, 1000f) == 1;
        assert ButtonsLayout.pxToPermille(0.5f, 1000f) == 1;
        assert ButtonsLayout.pxToPermille(-0.6f, 1000f) == -1;
        assert ButtonsLayout.pxToPermille(-0.4f, 1000f) == 0;
    }

    // 双击/重置：单键或十字偏移归零；全部偏移复位保留档位与模式
    private static void testEditResetKeepsScale() {
        ButtonsLayout l = ButtonsLayout
                .load("v1|g:50,-40|s:1250|d:30,-20|A:10,10|B:-5,5|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:1");

        l.resetControl(4);
        assert l.aDx == 0 && l.aDy == 0;
        assert l.bDx == -5 && l.groupDx == 50 && l.dpadDx == 30;

        l.resetControl(0);
        assert l.dpadDx == 0 && l.dpadDy == 0;

        l.resetAllOffsets();
        assert l.groupDx == 0 && l.groupDy == 0;
        assert l.dpadDx == 0 && l.dpadDy == 0;
        assert l.aDx == 0 && l.aDy == 0 && l.bDx == 0 && l.bDy == 0;
        assert l.startDx == 0 && l.startDy == 0 && l.selectDx == 0 && l.selectDy == 0;
        // 保留档位与显示模式
        assert l.scale == 1250;
        assert l.mode == 1;
    }

    // 显示模式循环 0→1→2→0
    private static void testEditCycleMode() {
        ButtonsLayout l = ButtonsLayout.load(DEF_STR);
        assert l.mode == 0;
        l.cycleMode();
        assert l.mode == 1;
        l.cycleMode();
        assert l.mode == 2;
        l.cycleMode();
        assert l.mode == 0;
    }

    // move 落到空白返回 -1 后：指针已摘除/计数归零，up 返回 -1 且掩码不含该键
    private static void testTouchMoveToBlankThenUp() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        boxes[4] = new ButtonsLayout.Box(0f, 0f, 200f, 200f, 50f);
        TouchState s = new TouchState(boxes);
        assert s.down(0, 100f, 100f) == 4;
        assert (s.pressedMask() & (1 << 4)) != 0;
        assert s.move(0, -1000f, -1000f) == -1;
        assert (s.pressedMask() & (1 << 4)) == 0;
        assert s.up(0) == -1;
        assert s.pressedMask() == 0;
    }

    // 同一 pointerId 重复 down：旧键计数先减，再记新键；旧键不留残计数
    private static void testTouchRepeatedDown() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        boxes[4] = new ButtonsLayout.Box(0f, 0f, 100f, 100f, 50f);
        boxes[5] = new ButtonsLayout.Box(100f, 0f, 200f, 100f, 50f);
        TouchState s = new TouchState(boxes);
        assert s.down(0, 50f, 50f) == 4;
        assert s.down(0, 150f, 50f) == 5;
        assert (s.pressedMask() & (1 << 4)) == 0;
        assert (s.pressedMask() & (1 << 5)) != 0;
        assert s.up(0) == 5;
        assert s.pressedMask() == 0;
    }

    // m:2（极简）load→save roundtrip 等值
    private static void testSerializeMinimalMode() {
        String minimal = "v1|g:0,0|s:1000|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:2";
        assert ButtonsLayout.load(minimal).save().equals(minimal);
    }

    // 档位平局边界：1125→1250，1375→1500（以 nearestScale 现有行为固定）
    private static void testScaleBoundary() {
        String b1125 = "v1|g:0,0|s:1125|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";
        assert ButtonsLayout.load(b1125).save().contains("s:1250");
        String b1375 = "v1|g:0,0|s:1375|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";
        assert ButtonsLayout.load(b1375).save().contains("s:1500");
    }

    // d:0,-30：十字 y 方向几何（cy 下移 32.4px，x 不变；单键不动）
    private static void testDpadShiftY() {
        ButtonsLayout.Box[] d = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        ButtonsLayout.Box[] b = ButtonsLayout
                .load("v1|g:0,0|s:1000|d:0,-30|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .boxes(1620, 1080);
        for (int i = 0; i < 4; i++) {
            close(b[i].centerX(), d[i].centerX(), "dpad y cx");
            close(b[i].centerY(), d[i].centerY() - 32.4f, "dpad y cy");
        }
        for (int i = 4; i < 9; i++) {
            close(b[i].centerX(), d[i].centerX(), "key cx");
            close(b[i].centerY(), d[i].centerY(), "key cy");
        }
    }

    // addKeyOffset 默认分支：id<4 落到十字偏移，不影响单键
    private static void testAddKeyOffsetDefault() {
        ButtonsLayout l = ButtonsLayout.load(DEF_STR);
        l.addKeyOffset(0, 10, -10);
        assert l.dpadDx == 10 && l.dpadDy == -10;
        assert l.aDx == 0 && l.aDy == 0 && l.bDx == 0 && l.bDy == 0;
        assert l.startDx == 0 && l.startDy == 0 && l.selectDx == 0 && l.selectDy == 0;
    }

    // resetControl 未知 id：不抛异常、不改任何偏移
    private static void testResetControlUnknown() {
        ButtonsLayout l = ButtonsLayout
                .load("v1|g:50,-40|s:1250|d:30,-20|A:10,10|B:-5,5|START:2,2|SELECT:-3,-3|R2:0,0|R2L:0,0|m:1");
        l.resetControl(999);
        l.resetControl(-1);
        assert l.groupDx == 50 && l.groupDy == -40;
        assert l.dpadDx == 30 && l.dpadDy == -20;
        assert l.aDx == 10 && l.aDy == 10 && l.bDx == -5 && l.bDy == 5;
        assert l.startDx == 2 && l.startDy == 2 && l.selectDx == -3 && l.selectDy == -3;
    }

    // S4: 十字包围盒天然正方形（横纵半展同取屏高 95‰）；四臂外缘到中心距离两两相等（0.01）
    private static void testDpadBboxSquare() {
        ButtonsLayout.Box[] b = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        float left = b[2].left, right = b[3].right;
        float top = b[0].top, bottom = b[1].bottom;
        float bw = right - left, bh = bottom - top;
        assert Math.abs(bw - bh) <= 0.5f : "bbox not square: " + bw + " x " + bh;
        float cx = (left + right) / 2f, cy = (top + bottom) / 2f;
        for (int i = 0; i < 4; i++) {
            float d = (float) Math.hypot(b[i].centerX() - cx, b[i].centerY() - cy) + b[i].radius;
            close(d, (float) Math.hypot(b[0].centerX() - cx, b[0].centerY() - cy) + b[0].radius, "arm outer dist");
        }
    }

    // S4: 1620x1080/scale1000/无偏移：中心 (275.4, 756.0)，四边 105.84 / 444.96 / 586.44 / 925.56，包围盒 339.12×339.12，外缘距 169.56
    private static void testDpadDefaultGeometry() {
        ButtonsLayout.Box[] b = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        close((b[0].centerX() + b[1].centerX()) / 2f, 275.4f, "dpad cx");
        close((b[0].centerY() + b[1].centerY()) / 2f, 756.0f, "dpad cy");
        close(b[2].left, 105.84f, "dpad left");
        close(b[3].right, 444.96f, "dpad right");
        close(b[0].top, 586.44f, "dpad top");
        close(b[1].bottom, 925.56f, "dpad bottom");
        close(b[3].right - b[2].left, 339.12f, "dpad bbox w");
        close(b[1].bottom - b[0].top, 339.12f, "dpad bbox h");
        float cx = (b[2].left + b[3].right) / 2f;
        float cy = (b[0].top + b[1].bottom) / 2f;
        close((float) Math.hypot(b[0].centerX() - cx, b[0].centerY() - cy) + b[0].radius, 169.56f, "outer dist");
    }

    // S4: 3 屏 × 3 档 scale × 3 偏移：包围盒始终正方形（|w−h|≤0.5），四臂外缘到中心距离两两相等
    private static void testDpadSquareAcrossScreens() {
        int[][] screens = {{1620, 1080}, {1920, 1080}, {1636, 1080}};
        int[] scales = {1000, 1250, 1500};
        int[][] offs = {{0, 0}, {300, 300}, {-300, -300}};
        for (int[] wh : screens) {
            for (int s : scales) {
                for (int[] off : offs) {
                    String str = "v1|g:0,0|s:" + s + "|d:" + off[0] + "," + off[1]
                            + "|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";
                    ButtonsLayout.Box[] b = ButtonsLayout.load(str).boxes(wh[0], wh[1]);
                    float bw = b[3].right - b[2].left;
                    float bh = b[1].bottom - b[0].top;
                    assert Math.abs(bw - bh) <= 0.5f : str + " bbox " + bw + " x " + bh;
                    float cx = (b[2].left + b[3].right) / 2f;
                    float cy = (b[0].top + b[1].bottom) / 2f;
                    float d0 = (float) Math.hypot(b[0].centerX() - cx, b[0].centerY() - cy) + b[0].radius;
                    for (int i = 1; i < 4; i++) {
                        float d = (float) Math.hypot(b[i].centerX() - cx, b[i].centerY() - cy) + b[i].radius;
                        close(d, d0, "arm outer dist");
                    }
                }
            }
        }
    }

    // S4: 偏移原样生效、不被平移钳制；save() 原样回吐 d:-300,-300
    private static void testDpadNoClampRegression() {
        String str = "v1|g:0,0|s:1000|d:-300,-300|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";
        ButtonsLayout l = ButtonsLayout.load(str);
        ButtonsLayout.Box[] b = l.boxes(1620, 1080);
        // 默认中心 (275.4, 756.0)；偏移 −300‰×1080 = −324px，x/y 同移
        close((b[0].centerX() + b[1].centerX()) / 2f, 275.4f - 324f, "dpad cx shifted");
        close((b[0].centerY() + b[1].centerY()) / 2f, 756.0f - 324f, "dpad cy shifted");
        assert l.save().equals(str) : "write-back: " + l.save();
        assert l.save().contains("|d:-300,-300");
    }

    // S4: 任意偏移/档位下四臂仍等长：包围盒保持正方形
    private static void testDpadArmsEqualAfterOffset() {
        int[][] screens = {{1620, 1080}, {1920, 1080}, {1636, 1080}};
        int[] scales = {1000, 1250, 1500};
        int[][] offs = {{0, 0}, {300, 300}, {-300, -300}};
        for (int[] wh : screens) {
            for (int s : scales) {
                for (int[] off : offs) {
                    String str = "v1|g:0,0|s:" + s + "|d:" + off[0] + "," + off[1]
                            + "|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0";
                    ButtonsLayout.Box[] b = ButtonsLayout.load(str).boxes(wh[0], wh[1]);
                    float bw = b[3].right - b[2].left;
                    float bh = b[1].bottom - b[0].top;
                    assert Math.abs(bw - bh) <= 0.5f : str + " bbox " + bw + " x " + bh;
                }
            }
        }
    }

    // S1: dp = clamp(0.035*min, 1, 6)：中段 / 下限 / 上限
    private static void testArtDp() {
        close(ControlsArt.dp(100f, 100f), 3.5f, "dp mid");
        close(ControlsArt.dp(10f, 10f), 1.0f, "dp floor");
        close(ControlsArt.dp(1000f, 1000f), 6.0f, "dp cap");
    }

    // S1: A 未按下：r=0.47*min、玻璃底、环描边、字母色 A、字号 0.46*h、暗影带 1.5*dp
    private static void testArtFaceANormal() {
        ControlsArt.Shape[] s = ControlsArt.planFace(4, new float[]{0f, 0f, 180f, 180f}, false);
        assert s.length == 2;
        ControlsArt.Shape body = s[0];
        ControlsArt.Shape letter = s[1];
        assert body.kind == ControlsArt.KIND_CIRCLE;
        close(body.x, 5.4f, "body left");
        close(body.y, 0.9f, "body y");
        close(body.w, 169.2f, "body w");
        close(body.h, 169.2f, "body h");
        assert body.fill == 0xC81A1D23;
        assert body.stroke == 0x40FFFFFF;
        close(body.strokeWidth, 6.0f, "body strokeWidth");
        close(body.shadowDy, 9.0f, "body shadowDy");
        assert body.shadowColor == 0x40000000;
        assert "A".equals(letter.text);
        assert letter.fill == 0xE66E5B5B;
        close(letter.textSize, 82.8f, "letter textSize");
        assert letter.strokeWidth == 0f;
    }

    // S1: A 按下：A 强调底、A 字母描边、2*dp 描边、字母白色
    private static void testArtFaceAPressed() {
        ControlsArt.Shape[] s = ControlsArt.planFace(4, new float[]{0f, 0f, 180f, 180f}, true);
        ControlsArt.Shape body = s[0];
        ControlsArt.Shape letter = s[1];
        assert body.fill == 0x8C6E5B5B;
        assert body.stroke == 0xE66E5B5B;
        close(body.strokeWidth, 12.0f, "pressed strokeWidth");
        assert letter.fill == 0xE6FFFFFF;
        assert "A".equals(letter.text);
    }

    // S1: B 未按下字母色 B；B 按下 B 强调底 + B 字母描边 + 白色字母
    private static void testArtFaceB() {
        ControlsArt.Shape[] up = ControlsArt.planFace(5, new float[]{0f, 0f, 180f, 180f}, false);
        assert up[0].fill == 0xC81A1D23;
        assert up[0].stroke == 0x40FFFFFF;
        assert up[1].fill == 0xE65B8CFF;
        ControlsArt.Shape[] p = ControlsArt.planFace(5, new float[]{0f, 0f, 180f, 180f}, true);
        assert p[0].fill == 0x8C5B8CFF;
        assert p[0].stroke == 0xE65B8CFF;
        assert p[1].fill == 0xE6FFFFFF;
        assert "B".equals(p[1].text);
    }

    // S1: 暗影带退化 w=40,h=20：dp=1.0、r=9.4、2r=18.8、band=1.2、bodyY=y0
    private static void testArtFaceDegenerateBand() {
        ControlsArt.Shape[] s = ControlsArt.planFace(4, new float[]{0f, 0f, 40f, 20f}, false);
        ControlsArt.Shape body = s[0];
        close(body.x, 10.6f, "deg body left");
        close(body.y, 0f, "deg body y");
        close(body.w, 18.8f, "deg body w");
        close(body.h, 18.8f, "deg body h");
        close(body.shadowDy, 1.2f, "deg band");
    }

    // S1: 未知 control（6 / 0）返回空数组
    private static void testArtFaceUnknownControl() {
        assert ControlsArt.planFace(6, new float[]{0f, 0f, 100f, 100f}, false).length == 0;
        assert ControlsArt.planFace(0, new float[]{0f, 0f, 100f, 100f}, true).length == 0;
    }

    // S1: 十字几何 t/outer/inner/hubR、hub 圆心 = 包围盒中心；无按压返回 2 个形状
    private static void testArtDpad() {
        ControlsArt.Shape[] s = ControlsArt.planDpad(new float[]{0f, 0f, 120f, 120f}, -1);
        assert s.length == 2;
        ControlsArt.Shape body = s[0];
        ControlsArt.Shape hub = s[1];
        assert body.kind == ControlsArt.KIND_DPAD;
        assert hub.kind == ControlsArt.KIND_CIRCLE;
        close(body.radius, 5.6f, "outer");
        close(body.innerRadius, 4.0f, "inner");
        assert body.fill == 0xC81A1D23;
        assert body.stroke == 0x33FFFFFF;
        close(body.strokeWidth, 4.2f, "dpad strokeWidth");
        close(body.shadowDy, 8.4f, "dpad shadowDy");
        assert body.shadowColor == 0x40000000;
        assert hub.fill == 0xE612161C;
        assert hub.stroke == 0x35FFFFFF;
        close(hub.strokeWidth, 6.3f, "hub strokeWidth");
        close(hub.x, 42f, "hub x");
        close(hub.y, 42f, "hub y");
        close(hub.w, 36f, "hub w");
        close(hub.h, 36f, "hub h");
        assert hub.shadowDy == 0f;
    }

    // S1: UP 按下返回 3 个形状；楔形 = UP 臂矩形四边内缩 0.12*t
    private static void testArtDpadWedge() {
        ControlsArt.Shape[] s = ControlsArt.planDpad(new float[]{0f, 0f, 120f, 120f}, 0);
        assert s.length == 3;
        ControlsArt.Shape wedge = s[2];
        assert wedge.kind == ControlsArt.KIND_RRECT;
        close(wedge.x, 44.8f, "wedge x");
        close(wedge.y, 4.8f, "wedge y");
        close(wedge.w, 30.4f, "wedge w");
        close(wedge.h, 30.4f, "wedge h");
        close(wedge.radius, 4.0f, "wedge radius");
        assert wedge.fill == 0x66FFFFFF;
        assert wedge.strokeWidth == 0f;
        assert wedge.shadowDy == 0f;
    }

    // S1: crossOutline n=12；凸角用 outer 退让、凹角下标 2 用 inner 退让
    private static void testArtCrossOutline() {
        float[] o = ControlsArt.crossOutline(new float[]{0f, 0f, 120f, 120f}, 5.6f, 4.0f);
        assert o[0] == 12f;
        assert o.length == 1 + 12 * 6;
        // 段 0：凸角顶点 {40,0}，入点 y = y0 + outer
        close(o[1], 40f, "seg0 p.x");
        close(o[2], 5.6f, "seg0 p.y");
        close(o[3], 40f, "seg0 ctrl.x");
        close(o[4], 0f, "seg0 ctrl.y");
        // 段 1：凸角 {80,0}，出点退让 outer
        close(o[11], 80f, "seg1 q.x");
        close(o[12], 5.6f, "seg1 q.y");
        // 段 2：凹角 {80,40}，退让 inner
        close(o[14], 36f, "seg2 p.y");
        close(o[17], 84f, "seg2 q.x");
    }

    // S5: pill 几何（1620x1080/scale1000）：高=现状直径 112.32、宽=2.5×高 280.8、圆角=半高；中心沿用旧公式
    private static void testPillGeometry() {
        ButtonsLayout.Box[] b = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        for (int i = 6; i < 8; i++) {
            float h = b[i].bottom - b[i].top;
            float w = b[i].right - b[i].left;
            close(h, 112.32f, "pill h");
            close(w, 280.8f, "pill w");
            close(w / h, 2.5f, "pill aspect");
            close(b[i].radius, h / 2f, "pill radius");
            close(b[i].centerY(), 421.2f, "pill cy");
        }
        close(b[6].centerX(), 1357.56f, "START cx");
        close(b[6].left, 1217.16f, "START left");
        close(b[6].right, 1497.96f, "START right");
        close(b[6].top, 365.04f, "START top");
        close(b[6].bottom, 477.36f, "START bottom");
        close(b[7].centerX(), 210.6f, "SELECT cx");
        close(b[7].left, 70.2f, "SELECT left");
        close(b[7].right, 351.0f, "SELECT right");
        close(b[7].top, 365.04f, "SELECT top");
        close(b[7].bottom, 477.36f, "SELECT bottom");
    }

    // S5: scale 1250/1500 高宽按比例放大；addKeyOffset 后中心按 dx*h/1000、dy*h/1000 精确平移，尺寸不变
    private static void testPillScaleAndOffset() {
        ButtonsLayout.Box[] d = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        ButtonsLayout.Box[] m = ButtonsLayout
                .load("v1|g:0,0|s:1250|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .boxes(1620, 1080);
        ButtonsLayout.Box[] l = ButtonsLayout
                .load("v1|g:0,0|s:1500|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|R2:0,0|R2L:0,0|m:0")
                .boxes(1620, 1080);
        for (int i = 6; i < 8; i++) {
            close(m[i].bottom - m[i].top, (d[i].bottom - d[i].top) * 1.25f, "pill h 1250");
            close(m[i].right - m[i].left, (d[i].right - d[i].left) * 1.25f, "pill w 1250");
            close(m[i].radius, d[i].radius * 1.25f, "pill r 1250");
            close(l[i].bottom - l[i].top, (d[i].bottom - d[i].top) * 1.5f, "pill h 1500");
            close(l[i].right - l[i].left, (d[i].right - d[i].left) * 1.5f, "pill w 1500");
            close(l[i].radius, d[i].radius * 1.5f, "pill r 1500");
        }
        ButtonsLayout o = ButtonsLayout.load(DEF_STR);
        o.addKeyOffset(6, 30, -20);
        ButtonsLayout.Box[] bo = o.boxes(1620, 1080);
        close(bo[6].centerX(), d[6].centerX() + 32.4f, "pill dx");
        close(bo[6].centerY(), d[6].centerY() - 21.6f, "pill dy");
        close(bo[6].bottom - bo[6].top, d[6].bottom - d[6].top, "pill h after offset");
        close(bo[6].right - bo[6].left, d[6].right - d[6].left, "pill w after offset");
    }

    // S5: pill 外接矩形命中：左右端内 2px、上缘内 2px、左端靠边角（圆形会漏）命中；左端外 12%+1px 不命中
    private static void testPillRectHit() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        // 矩形 100..380.8 × 100..212.32，圆角半径 56.16 → pad = 6.7392
        boxes[6] = new ButtonsLayout.Box(100f, 100f, 380.8f, 212.32f, 56.16f);
        TouchState s = new TouchState(boxes);
        float cy = 156.16f;
        assert s.down(0, 102f, cy) == 6 : "pill left inner";
        assert s.down(1, 378.8f, cy) == 6 : "pill right inner";
        assert s.down(2, 240.4f, 102f) == 6 : "pill top inner";
        // 左端靠上角：矩形内，但距中心 (~148.6) 远大于圆半径 56.16 —— 圆形会漏、矩形能中
        assert s.down(3, 102f, 102f) == 6 : "pill corner rect hit";
        // 左端外 pad + 1：不命中
        assert s.down(4, 100f - 56.16f * 0.12f - 1f, cy) == -1 : "pill left outside";
        s.cancelAll();
    }

    // S8: planPill 只返回本体 RRECT（顶部高光窄条已移除）：半高圆角/玻璃底/按下强调底/1px 描边/1.5dp 暗影
    private static void testPillPlanShapes() {
        float[] rect = {0f, 0f, 280.8f, 112.32f};
        ControlsArt.Shape[] up = ControlsArt.planPill(rect, false);
        assert up.length == 1;
        ControlsArt.Shape body = up[0];
        assert body.kind == ControlsArt.KIND_RRECT;
        close(body.radius, 56.16f, "pill body radius");
        assert body.fill == 0xC81A1D23;
        assert body.stroke == 0x33FFFFFF;
        close(body.strokeWidth, 1f, "pill strokeWidth");
        float d = ControlsArt.dp(280.8f, 112.32f);
        close(body.shadowDy, 1.5f * d, "pill shadowDy");
        assert body.shadowColor == 0x40000000;

        ControlsArt.Shape[] p = ControlsArt.planPill(rect, true);
        assert p.length == 1;
        assert p[0].fill == 0xE63C4658;
        assert p[0].stroke == 0x33FFFFFF;
    }

    // S5: 拖动后 save() 含新偏移，load(save()) 再 boxes() 结果一致（持久化回路不变）
    private static void testPillDragPersist() {
        ButtonsLayout o = ButtonsLayout.load(DEF_STR);
        o.addKeyOffset(6, 25, -15);
        o.addKeyOffset(7, -10, 20);
        String saved = o.save();
        ButtonsLayout r = ButtonsLayout.load(saved);
        ButtonsLayout.Box[] before = o.boxes(1620, 1080);
        ButtonsLayout.Box[] after = r.boxes(1620, 1080);
        for (int i = 6; i < 8; i++) {
            close(after[i].left, before[i].left, "persist left");
            close(after[i].top, before[i].top, "persist top");
            close(after[i].right, before[i].right, "persist right");
            close(after[i].bottom, before[i].bottom, "persist bottom");
            close(after[i].radius, before[i].radius, "persist radius");
        }
        assert saved.contains("|START:25,-15");
        assert saved.contains("|SELECT:-10,20");
    }

    // R2：默认几何固定在 A/B 上方，A/B 与十字不动；START/SELECT 上移 50‰
    private static void testR2Geometry() {
        ButtonsLayout.Box[] b = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        assert b.length == 10;
        close(b[8].centerX(), 1357.56f, "R2 cx");
        close(b[8].centerY(), 556.2f, "R2 cy");
        close(b[8].radius, 54f, "R2 r");
        assert b[8].centerY() < b[4].centerY() : "R2 above A center";
        assert b[8].centerY() < b[5].centerY() : "R2 above B center";
        assert b[8].bottom < b[4].top : "R2 above A box";
        assert b[8].bottom < b[5].top : "R2 above B box";
        close(b[4].centerX(), 1458f, "A cx unchanged");
        close(b[4].centerY(), 712.8f, "A cy unchanged");
        close(b[6].centerY(), 421.2f, "START moved up");
        close(b[7].centerY(), 421.2f, "SELECT moved up");
        assert b[6].bottom < b[8].top : "START above R2";
    }

    // R2：命中置位 bit8、抬起清零；不随 SELECT 单键偏移移动，但随整组平移
    private static void testR2HitMask() {
        ButtonsLayout.Box[] boxes = emptyBoxes();
        boxes[8] = new ButtonsLayout.Box(100f, 100f, 300f, 300f, 100f);
        TouchState s = new TouchState(boxes);
        assert s.down(0, 200f, 200f) == 8;
        assert (s.pressedMask() & (1 << 8)) != 0;
        assert s.up(0) == 8;
        assert s.pressedMask() == 0;

        ButtonsLayout l = ButtonsLayout.load(DEF_STR);
        l.addKeyOffset(7, 30, -20);
        ButtonsLayout.Box[] moved = l.boxes(1620, 1080);
        close(moved[8].centerX(), 1357.56f, "R2 fixed x");
        close(moved[8].centerY(), 556.2f, "R2 fixed y");
        close(moved[7].centerX(), 243.0f, "SELECT moved");
        TouchState real = new TouchState(moved);
        assert real.down(0, 1357.56f, 556.2f) == 8;

        ButtonsLayout g = ButtonsLayout.load(DEF_STR);
        g.addGroupOffset(50, -40);
        ButtonsLayout.Box[] gb = g.boxes(1620, 1080);
        close(gb[8].centerX(), 1357.56f + 54f, "R2 group dx");
        close(gb[8].centerY(), 556.2f - 43.2f, "R2 group dy");
    }

    // R2：planFace(8) 产出 2 个形状，标签为 "R2"，强调色与 A/B 不同
    private static void testR2FaceArt() {
        ControlsArt.Shape[] s = ControlsArt.planFace(8, new float[]{0f, 0f, 180f, 180f}, false);
        assert s.length == 2;
        assert "R2".equals(s[1].text);
        assert s[1].fill != 0xE66E5B5B && s[1].fill != 0xE65B8CFF;
        ControlsArt.Shape[] p = ControlsArt.planFace(8, new float[]{0f, 0f, 180f, 180f}, true);
        assert p.length == 2;
        assert "R2".equals(p[1].text);
        assert p[0].fill != 0x8C6E5B5B && p[0].fill != 0x8C5B8CFF;
    }

    // R2：单键拖动写入独立偏移，save 含 |R2:dx,dy，load 回读等同，双击复位归零
    private static void testR2DragPersist() {
        ButtonsLayout o = ButtonsLayout.load(DEF_STR);
        ButtonsLayout.Box[] base = o.boxes(1620, 1080);
        o.addKeyOffset(8, 25, -15);
        ButtonsLayout.Box[] moved = o.boxes(1620, 1080);
        close(moved[8].centerX(), base[8].centerX() + 27f, "R2 drag dx");
        close(moved[8].centerY(), base[8].centerY() - 16.2f, "R2 drag dy");
        close(moved[8].radius, base[8].radius, "R2 drag radius");

        String saved = o.save();
        assert saved.contains("|R2:25,-15") : "save: " + saved;
        ButtonsLayout r = ButtonsLayout.load(saved);
        ButtonsLayout.Box[] after = r.boxes(1620, 1080);
        close(after[8].left, moved[8].left, "R2 persist left");
        close(after[8].top, moved[8].top, "R2 persist top");
        close(after[8].right, moved[8].right, "R2 persist right");
        close(after[8].bottom, moved[8].bottom, "R2 persist bottom");

        o.resetControl(8);
        ButtonsLayout.Box[] reset = o.boxes(1620, 1080);
        close(reset[8].centerX(), base[8].centerX(), "R2 reset cx");
        close(reset[8].centerY(), base[8].centerY(), "R2 reset cy");
    }

    // R2：带偏移的 v1 串原样回吐；旧串缺 R2 时默认 0,0
    private static void testR2LayoutRoundTrip() {
        assert ButtonsLayout.load(DEF_STR).save().equals(DEF_STR);
        String mod = "v1|g:50,-40|s:1250|d:30,-20|A:10,10|B:-5,5|START:0,0|SELECT:0,0|R2:12,-34|R2L:0,0|m:1";
        assert ButtonsLayout.load(mod).save().equals(mod);
        String legacy = "v1|g:0,0|s:1000|d:0,0|A:0,0|B:0,0|START:0,0|SELECT:0,0|m:0";
        assert ButtonsLayout.load(legacy).save().equals(DEF_STR);
    }

    // R2L：左侧 R2 默认几何 170‰/492‰/50‰，位于 SELECT 下方与十字上方，右侧 R2 不变
    private static void testR2LeftGeometry() {
        ButtonsLayout.Box[] b = ButtonsLayout.load(DEF_STR).boxes(1620, 1080);
        assert b.length == 10 : "boxes length: " + b.length;
        close(b[9].centerX(), 275.4f, "R2L cx");
        close(b[9].centerY(), 531.36f, "R2L cy");
        close(b[9].radius, 54f, "R2L r");
        assert b[9].top >= b[7].bottom - 0.01f : "R2L below SELECT";
        assert b[9].bottom < b[0].top : "R2L above D-pad";
        close(b[8].centerX(), 1357.56f, "R2 cx unchanged");
        close(b[8].centerY(), 556.2f, "R2 cy unchanged");
        close(b[8].radius, 54f, "R2 r unchanged");
    }

    // R2L：命中置位 bit9、抬起清零；真实默认布局下可命中
    private static void testR2LeftHitMask() {
        ButtonsLayout.Box[] boxes = new ButtonsLayout.Box[10];
        ButtonsLayout.Box far = new ButtonsLayout.Box(-10000f, -10000f, -9999f, -9999f, 1f);
        for (int i = 0; i < boxes.length; i++) {
            boxes[i] = far;
        }
        boxes[9] = new ButtonsLayout.Box(100f, 100f, 300f, 300f, 100f);
        TouchState s = new TouchState(boxes);
        assert s.down(0, 200f, 200f) == 9;
        assert (s.pressedMask() & (1 << 9)) != 0;
        assert s.up(0) == 9;
        assert s.pressedMask() == 0;

        TouchState real = new TouchState(ButtonsLayout.load(DEF_STR).boxes(1620, 1080));
        assert real.down(0, 275.4f, 531.36f) == 9;
    }

    // R2L：拖动写入独立偏移；save 含 |R2L:25,-15；load(save()) 回读等同；双击复位归零
    private static void testR2LeftDragPersist() {
        ButtonsLayout o = ButtonsLayout.load(DEF_STR);
        ButtonsLayout.Box[] base = o.boxes(1620, 1080);
        o.addKeyOffset(9, 25, -15);
        ButtonsLayout.Box[] moved = o.boxes(1620, 1080);
        close(moved[9].centerX(), base[9].centerX() + 27f, "R2L drag dx");
        close(moved[9].centerY(), base[9].centerY() - 16.2f, "R2L drag dy");
        close(moved[9].radius, base[9].radius, "R2L drag radius");
        close(moved[8].centerX(), base[8].centerX(), "R2 unchanged by R2L drag");
        close(moved[0].centerX(), base[0].centerX(), "D-pad unchanged by R2L drag");

        String saved = o.save();
        assert saved.contains("|R2L:25,-15") : "save: " + saved;
        ButtonsLayout.Box[] after = ButtonsLayout.load(saved).boxes(1620, 1080);
        close(after[9].left, moved[9].left, "R2L persist left");
        close(after[9].top, moved[9].top, "R2L persist top");
        close(after[9].right, moved[9].right, "R2L persist right");
        close(after[9].bottom, moved[9].bottom, "R2L persist bottom");

        o.resetControl(9);
        ButtonsLayout.Box[] reset = o.boxes(1620, 1080);
        close(reset[9].centerX(), base[9].centerX(), "R2L reset cx");
        close(reset[9].centerY(), base[9].centerY(), "R2L reset cy");
    }

    // R2L：planFace(9) 与右侧 R2 同标签、同强调色
    private static void testR2LeftFaceArt() {
        ControlsArt.Shape[] s = ControlsArt.planFace(9, new float[]{0f, 0f, 180f, 180f}, false);
        assert s.length == 2;
        assert "R2".equals(s[1].text);
        assert s[1].fill == 0xE65BD98C;
        ControlsArt.Shape[] p = ControlsArt.planFace(9, new float[]{0f, 0f, 180f, 180f}, true);
        assert p.length == 2;
        assert "R2".equals(p[1].text);
        assert p[0].fill == 0x8C5BD98C;
    }
}
