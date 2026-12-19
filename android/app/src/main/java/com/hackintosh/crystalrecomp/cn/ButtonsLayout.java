package com.hackintosh.crystalrecomp.cn;

/**
 * 虚拟按键布局模型。零 Android 依赖，可在纯 JVM 下编译测试。
 * 数组下标即按钮 id：0=UP, 1=DOWN, 2=LEFT, 3=RIGHT, 4=A, 5=B, 6=START, 7=SELECT, 8=R2, 9=R2L。
 */
public class ButtonsLayout {

    // 默认几何（千分比；x 以屏宽为基准，y/半径以屏高为基准）
    // 下标 0..3 的十字位置不再读这两组数组：十字由单中心 + 横纵同取屏高的半展生成。
    private static final int[] DEF_CX = {130, 130, 35, 225, 900, 775, 838, 130, 838, 170};
    private static final int[] DEF_CY = {605, 795, 700, 700, 660, 800, 390, 390, 515, 492};
    private static final int[] DEF_R = {62, 62, 62, 62, 85, 85, 52, 52, 50, 50};

    // 十字中心：x 按屏宽 170‰，y 按屏高 700‰；半展 95‰ 按屏高，横纵共用。
    private static final int DPAD_CX_PERMILLE = 170;
    private static final int DPAD_CY_PERMILLE = 700;
    private static final int DPAD_SPREAD_PERMILLE = 95;

    // START/SELECT pill：宽 = 2.5 × 高（高度沿用现状圆形直径）。
    private static final float PILL_ASPECT = 2.5f;

    private static final int OFFSET_LIMIT = 300;

    public int groupDx = 0;
    public int groupDy = 0;
    public int scale = 1000;
    public int dpadDx = 0;
    public int dpadDy = 0;
    public int aDx = 0;
    public int aDy = 0;
    public int bDx = 0;
    public int bDy = 0;
    public int startDx = 0;
    public int startDy = 0;
    public int selectDx = 0;
    public int selectDy = 0;
    public int r2Dx = 0;
    public int r2Dy = 0;
    public int r2lDx = 0;
    public int r2lDy = 0;
    public int mode = 0;

    /** 计算各按钮视觉圆的外接方框（未含 12% 外扩）。 */
    public Box[] boxes(int w, int h) {
        Box[] out = new Box[10];
        for (int i = 0; i < 10; i++) {
            int keyDx;
            int keyDy;
            if (i < 4) {
                keyDx = dpadDx;
                keyDy = dpadDy;
            } else {
                switch (i) {
                    case 4: keyDx = aDx; keyDy = aDy; break;
                    case 5: keyDx = bDx; keyDy = bDy; break;
                    case 6: keyDx = startDx; keyDy = startDy; break;
                    case 8: keyDx = r2Dx; keyDy = r2Dy; break;
                    case 9: keyDx = r2lDx; keyDy = r2lDy; break;
                    default: keyDx = selectDx; keyDy = selectDy; break;
                }
            }
            float cxPx;
            float cyPx;
            if (i < 4) {
                float spreadPx = h * DPAD_SPREAD_PERMILLE / 1000f;
                float armX = i == 2 ? -spreadPx : i == 3 ? spreadPx : 0f;
                float armY = i == 0 ? -spreadPx : i == 1 ? spreadPx : 0f;
                cxPx = w * DPAD_CX_PERMILLE / 1000f + armX + (groupDx + keyDx) * h / 1000f;
                cyPx = h * DPAD_CY_PERMILLE / 1000f + armY + (groupDy + keyDy) * h / 1000f;
            } else {
                cxPx = w * DEF_CX[i] / 1000f + (groupDx + keyDx) * h / 1000f;
                cyPx = h * DEF_CY[i] / 1000f + (groupDy + keyDy) * h / 1000f;
            }
            float rPx = h * DEF_R[i] / 1000f * scale / 1000f;
            if (i == 6 || i == 7) {
                // pill：高 = 现状直径（2×rPx），宽 = 2.5×高；radius 语义为圆角半径 = 半高。
                float halfH = rPx;
                float halfW = PILL_ASPECT * halfH;
                out[i] = new Box(cxPx - halfW, cyPx - halfH, cxPx + halfW, cyPx + halfH, halfH);
            } else {
                out[i] = new Box(cxPx - rPx, cyPx - rPx, cxPx + rPx, cyPx + rPx, rPx);
            }
        }
        return out;
    }

    /** 尺寸档循环：1000→1250→1500→1000。 */
    public void cycleScale() {
        if (scale < 1250) {
            scale = 1250;
        } else if (scale < 1500) {
            scale = 1500;
        } else {
            scale = 1000;
        }
    }

    /** 显示模式循环：0→1→2→0。 */
    public void cycleMode() {
        mode = (mode + 1) % 3;
    }

    /** 整组偏移累加，累加后钳制到 ±300。 */
    public void addGroupOffset(int dx, int dy) {
        groupDx = clampOffset(groupDx + dx);
        groupDy = clampOffset(groupDy + dy);
    }

    /** 十字（刚体）偏移累加，累加后钳制到 ±300。 */
    public void addDpadOffset(int dx, int dy) {
        dpadDx = clampOffset(dpadDx + dx);
        dpadDy = clampOffset(dpadDy + dy);
    }

    /** 单键偏移累加（id 0..3 落到十字），累加后钳制到 ±300。 */
    public void addKeyOffset(int id, int dx, int dy) {
        switch (id) {
            case 4:
                aDx = clampOffset(aDx + dx);
                aDy = clampOffset(aDy + dy);
                break;
            case 5:
                bDx = clampOffset(bDx + dx);
                bDy = clampOffset(bDy + dy);
                break;
            case 6:
                startDx = clampOffset(startDx + dx);
                startDy = clampOffset(startDy + dy);
                break;
            case 7:
                selectDx = clampOffset(selectDx + dx);
                selectDy = clampOffset(selectDy + dy);
                break;
            case 8:
                r2Dx = clampOffset(r2Dx + dx);
                r2Dy = clampOffset(r2Dy + dy);
                break;
            case 9:
                r2lDx = clampOffset(r2lDx + dx);
                r2lDy = clampOffset(r2lDy + dy);
                break;
            default:
                dpadDx = clampOffset(dpadDx + dx);
                dpadDy = clampOffset(dpadDy + dy);
                break;
        }
    }

    /** 双击复位：单键或十字（id 0..3）偏移归零；未知 id 不改动任何偏移。 */
    public void resetControl(int id) {
        if (id >= 0 && id < 4) {
            dpadDx = 0;
            dpadDy = 0;
            return;
        }
        switch (id) {
            case 4:
                aDx = 0; aDy = 0;
                break;
            case 5:
                bDx = 0; bDy = 0;
                break;
            case 6:
                startDx = 0; startDy = 0;
                break;
            case 7:
                selectDx = 0; selectDy = 0;
                break;
            case 8:
                r2Dx = 0; r2Dy = 0;
                break;
            case 9:
                r2lDx = 0; r2lDy = 0;
                break;
            default:
                break;
        }
    }

    /** 清空所有偏移，保留尺寸档与显示模式。 */
    public void resetAllOffsets() {
        groupDx = 0; groupDy = 0;
        dpadDx = 0; dpadDy = 0;
        aDx = 0; aDy = 0;
        bDx = 0; bDy = 0;
        startDx = 0; startDy = 0;
        selectDx = 0; selectDy = 0;
        r2Dx = 0; r2Dy = 0;
        r2lDx = 0; r2lDy = 0;
    }

    /** 像素位移→千分比：Math.round(px*1000/dim)（x 传屏宽，y 传屏高）。 */
    public static int pxToPermille(float px, float dim) {
        return Math.round(px * 1000f / dim);
    }

    /** 序列化为布局串，不接触 SharedPreferences。 */
    public String save() {
        return "v1|g:" + groupDx + "," + groupDy
                + "|s:" + scale
                + "|d:" + dpadDx + "," + dpadDy
                + "|A:" + aDx + "," + aDy
                + "|B:" + bDx + "," + bDy
                + "|START:" + startDx + "," + startDy
                + "|SELECT:" + selectDx + "," + selectDy
                + "|R2:" + r2Dx + "," + r2Dy
                + "|R2L:" + r2lDx + "," + r2lDy
                + "|m:" + mode;
    }

    /** 纯解析，任何输入都不抛异常；非法/越界字段回落默认或钳制。 */
    public static ButtonsLayout load(String s) {
        ButtonsLayout layout = new ButtonsLayout();
        if (s == null) {
            return layout;
        }
        String[] parts = s.split("\\|");
        if (!parts[0].equals("v1")) {
            return layout;
        }
        for (int i = 1; i < parts.length; i++) {
            String token = parts[i];
            int colon = token.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = token.substring(0, colon);
            String val = token.substring(colon + 1);
            if (key.equals("g")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.groupDx = clampOffset(pair[0]);
                    layout.groupDy = clampOffset(pair[1]);
                }
            } else if (key.equals("d")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.dpadDx = clampOffset(pair[0]);
                    layout.dpadDy = clampOffset(pair[1]);
                }
            } else if (key.equals("A")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.aDx = clampOffset(pair[0]);
                    layout.aDy = clampOffset(pair[1]);
                }
            } else if (key.equals("B")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.bDx = clampOffset(pair[0]);
                    layout.bDy = clampOffset(pair[1]);
                }
            } else if (key.equals("START")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.startDx = clampOffset(pair[0]);
                    layout.startDy = clampOffset(pair[1]);
                }
            } else if (key.equals("SELECT")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.selectDx = clampOffset(pair[0]);
                    layout.selectDy = clampOffset(pair[1]);
                }
            } else if (key.equals("R2")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.r2Dx = clampOffset(pair[0]);
                    layout.r2Dy = clampOffset(pair[1]);
                }
            } else if (key.equals("R2L")) {
                int[] pair = parsePair(val);
                if (pair != null) {
                    layout.r2lDx = clampOffset(pair[0]);
                    layout.r2lDy = clampOffset(pair[1]);
                }
            } else if (key.equals("s")) {
                Integer v = parseInt(val);
                if (v != null) {
                    layout.scale = nearestScale(v.intValue());
                }
            } else if (key.equals("m")) {
                Integer v = parseInt(val);
                if (v != null && (v.intValue() == 1 || v.intValue() == 2)) {
                    layout.mode = v.intValue();
                }
            }
            // 未知键忽略
        }
        return layout;
    }

    private static int[] parsePair(String val) {
        String[] xy = val.split(",");
        if (xy.length != 2) {
            return null;
        }
        Integer x = parseInt(xy[0]);
        Integer y = parseInt(xy[1]);
        if (x == null || y == null) {
            return null;
        }
        return new int[]{x.intValue(), y.intValue()};
    }

    private static Integer parseInt(String v) {
        try {
            return Integer.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int clampOffset(int v) {
        if (v < -OFFSET_LIMIT) {
            return -OFFSET_LIMIT;
        }
        if (v > OFFSET_LIMIT) {
            return OFFSET_LIMIT;
        }
        return v;
    }

    private static int nearestScale(int v) {
        if (v < 1125) {
            return 1000;
        }
        if (v < 1375) {
            return 1250;
        }
        return 1500;
    }

    /** 视觉圆的外接方框 + 半径；contains 的外扩由调用方传 pad。 */
    public static final class Box {
        public final float left;
        public final float top;
        public final float right;
        public final float bottom;
        public final float radius;

        public Box(float left, float top, float right, float bottom, float radius) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.radius = radius;
        }

        public float centerX() {
            return (left + right) / 2f;
        }

        public float centerY() {
            return (top + bottom) / 2f;
        }

        public boolean contains(float x, float y, float pad) {
            return x >= left - pad && x <= right + pad
                    && y >= top - pad && y <= bottom + pad;
        }
    }
}
