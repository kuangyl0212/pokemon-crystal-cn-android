package com.hackintosh.crystalrecomp.cn;

/**
 * 虚拟按键形状规划器（纯 Java，零 Android 依赖，Java 8 语法）。
 *
 * <p>入参 {@code rect} / {@code crossRect} 约定为 {@code {x0, y0, w, h}}，
 * 其中 w/h 为宽高，不是右下角。本类只产出几何与颜色计划，光栅化由 View 侧完成。
 *
 * <p>形状 kind：{@link #KIND_CIRCLE}=1 圆；{@link #KIND_RRECT}=2 圆角矩形
 * （用 {@code radius} 作圆角）；{@link #KIND_DPAD}=4 十字连体轮廓
 * （用 {@code radius} / {@code innerRadius}）。
 */
public final class ControlsArt {

    public static final int KIND_CIRCLE = 1;
    public static final int KIND_RRECT  = 2;
    public static final int KIND_DPAD   = 4;

    public static final class Shape {
        public int kind;
        public float x, y, w, h;      // 外接矩形
        public float radius;          // 圆角（KIND_CIRCLE 忽略）
        public float innerRadius;     // 十字凹角圆角 / 楔形圆角
        public float strokeWidth;     // 0 = 不描边
        public int fill;              // ARGB
        public int stroke;            // ARGB
        public String text;           // null = 图形层；非 null = 字形层
        public float textSize;
        public float shadowDy;        // 0 = 不画暗影
        public int shadowColor;       // ARGB
    }

    private static final int GLASS = 0xC81A1D23;
    private static final int GLASS_PRESSED = 0xE63C4658;
    private static final int STROKE_GLASS = 0x33FFFFFF;
    private static final int STROKE_RING = 0x40FFFFFF;
    private static final int SHADOW = 0x40000000;
    private static final int LETTER_WHITE = 0xE6FFFFFF;
    private static final int LETTER_A = 0xE66E5B5B;
    private static final int LETTER_B = 0xE65B8CFF;
    private static final int ACCENT_A_PRESSED = 0x8C6E5B5B;
    private static final int ACCENT_B_PRESSED = 0x8C5B8CFF;
    private static final int LETTER_R2 = 0xE65BD98C;
    private static final int ACCENT_R2_PRESSED = 0x8C5BD98C;
    private static final int HUB_FILL = 0xE612161C;
    private static final int HUB_STROKE = 0x35FFFFFF;
    private static final int WEDGE_HIGHLIGHT = 0x66FFFFFF;

    private ControlsArt() {
    }

    public static float dp(float rectW, float rectH) {
        return Math.max(1f, Math.min(6f, 0.035f * Math.min(rectW, rectH)));
    }

    /** control: 4=A, 5=B, 8=R2, 9=R2L（与 ButtonsLayout 的 id 一致） */
    public static Shape[] planFace(int control, float[] rect, boolean pressed) {
        if (control != 4 && control != 5 && control != 8 && control != 9) {
            return new Shape[0];
        }
        float x0 = rect[0], y0 = rect[1], w = rect[2], h = rect[3];
        float min = Math.min(w, h);
        float cx = x0 + w / 2f;
        float cy = y0 + h / 2f;
        float r = 0.47f * min;
        float d = dp(w, h);
        float bodyH = 2f * r;
        float band = Math.min(1.5f * d, Math.max(0f, h - bodyH));
        float bodyY = y0 + Math.max(0f, (h - band - bodyH) / 2f);
        float left = cx - r;

        boolean isA = control == 4;
        boolean isB = control == 5;
        int accent = isA ? LETTER_A : isB ? LETTER_B : LETTER_R2;

        Shape body = new Shape();
        body.kind = KIND_CIRCLE;
        body.x = left;
        body.y = bodyY;
        body.w = 2f * r;
        body.h = 2f * r;
        body.fill = pressed ? (isA ? ACCENT_A_PRESSED : isB ? ACCENT_B_PRESSED : ACCENT_R2_PRESSED) : GLASS;
        body.stroke = pressed ? accent : STROKE_RING;
        body.strokeWidth = pressed ? 2f * d : d;
        body.shadowDy = band;
        body.shadowColor = SHADOW;

        Shape letter = new Shape();
        letter.kind = KIND_CIRCLE;
        letter.x = x0;
        letter.y = y0;
        letter.w = w;
        letter.h = h;
        letter.text = isA ? "A" : isB ? "B" : "R2";
        letter.fill = pressed ? LETTER_WHITE : accent;
        letter.textSize = 0.46f * h;
        letter.strokeWidth = 0f;

        return new Shape[]{body, letter};
    }

    /** START/SELECT：GBC 横向圆角长条（pill）—— 本体 RRECT（无顶部高光）。 */
    public static Shape[] planPill(float[] rect, boolean pressed) {
        float x0 = rect[0], y0 = rect[1], w = rect[2], h = rect[3];
        float d = dp(w, h);
        float radius = Math.min(w, h) / 2f;

        Shape body = new Shape();
        body.kind = KIND_RRECT;
        body.x = x0;
        body.y = y0;
        body.w = w;
        body.h = h;
        body.radius = radius;
        body.fill = pressed ? GLASS_PRESSED : GLASS;
        body.stroke = STROKE_GLASS;
        body.strokeWidth = 1f;
        body.shadowDy = 1.5f * d;
        body.shadowColor = SHADOW;

        return new Shape[]{body};
    }

    /** pressedControl: 0/1/2/3 = UP/DOWN/LEFT/RIGHT，-1 或其它 = 无按下 */
    public static Shape[] planDpad(float[] crossRect, int pressedControl) {
        float x0 = crossRect[0], y0 = crossRect[1], w = crossRect[2], h = crossRect[3];
        float x1 = x0 + w, y1 = y0 + h;
        float t = Math.min(w, h) / 3f;
        float cx = x0 + w / 2f;
        float cy = y0 + h / 2f;
        float half = t / 2f;
        float outer = 0.14f * t;
        float inner = 0.10f * t;
        float hubR = 0.45f * t;
        float d = dp(w, h);

        Shape body = new Shape();
        body.kind = KIND_DPAD;
        body.x = x0;
        body.y = y0;
        body.w = w;
        body.h = h;
        body.radius = outer;
        body.innerRadius = inner;
        body.fill = GLASS;
        body.stroke = STROKE_GLASS;
        body.strokeWidth = d;
        body.shadowDy = 2f * d;
        body.shadowColor = SHADOW;

        Shape hub = new Shape();
        hub.kind = KIND_CIRCLE;
        hub.x = cx - hubR;
        hub.y = cy - hubR;
        hub.w = 2f * hubR;
        hub.h = 2f * hubR;
        hub.fill = HUB_FILL;
        hub.stroke = HUB_STROKE;
        hub.strokeWidth = 1.5f * d;
        hub.shadowDy = 0f;

        if (pressedControl < 0 || pressedControl > 3) {
            return new Shape[]{body, hub};
        }

        float[] arm = armRect(pressedControl, x0, y0, x1, y1, cx, cy, half);
        float inset = 0.12f * t;
        Shape wedge = new Shape();
        wedge.kind = KIND_RRECT;
        wedge.x = arm[0] + inset;
        wedge.y = arm[1] + inset;
        wedge.w = arm[2] - arm[0] - 2f * inset;
        wedge.h = arm[3] - arm[1] - 2f * inset;
        wedge.radius = inner;
        wedge.fill = WEDGE_HIGHLIGHT;
        wedge.strokeWidth = 0f;
        wedge.shadowDy = 0f;

        return new Shape[]{body, hub, wedge};
    }

    private static float[] armRect(int control, float x0, float y0, float x1, float y1,
            float cx, float cy, float half) {
        switch (control) {
            case 0:
                return new float[]{cx - half, y0, cx + half, cy - half};
            case 1:
                return new float[]{cx - half, cy + half, cx + half, y1};
            case 2:
                return new float[]{x0, cy - half, cx - half, cy + half};
            case 3:
                return new float[]{cx + half, cy - half, x1, cy + half};
            default:
                return new float[]{cx - half, cy - half, cx + half, cy + half};
        }
    }

    /**
     * 十字轮廓倒角序列，供 View 侧直接喂 Path：
     * 返回 int[0]=段数 n，其后每段 6 个 float：startX,startY, ctrlX,ctrlY, endX,endY
     * （startX/Y 为 -Float.MAX_VALUE 之类哨兵在此不必要；第一段由调用方 moveTo）
     */
    public static float[] crossOutline(float[] crossRect, float outer, float inner) {
        float x0 = crossRect[0], y0 = crossRect[1], w = crossRect[2], h = crossRect[3];
        float x1 = x0 + w, y1 = y0 + h;
        float t = Math.min(w, h) / 3f;
        float cx = x0 + w / 2f;
        float cy = y0 + h / 2f;
        float half = t / 2f;

        float[][] pts = {
            {cx - half, y0}, {cx + half, y0}, {cx + half, cy - half}, {x1, cy - half},
            {x1, cy + half}, {cx + half, cy + half}, {cx + half, y1}, {cx - half, y1},
            {cx - half, cy + half}, {x0, cy + half}, {x0, cy - half}, {cx - half, cy - half}
        };
        boolean[] concave = {
            false, false, true, false, false, true, false, false, true, false, false, true
        };

        int n = pts.length;
        float[] out = new float[1 + n * 6];
        out[0] = n;
        for (int i = 0; i < n; i++) {
            float[] v = pts[i];
            float[] prev = pts[(i - 1 + n) % n];
            float[] next = pts[(i + 1) % n];
            float r = concave[i] ? inner : outer;
            float ax = v[0] - prev[0], ay = v[1] - prev[1];
            float al = (float) Math.hypot(ax, ay);
            float bx = next[0] - v[0], by = next[1] - v[1];
            float bl = (float) Math.hypot(bx, by);
            float px, py, qx, qy;
            if (al < 1e-6f || bl < 1e-6f) {
                px = v[0];
                py = v[1];
                qx = v[0];
                qy = v[1];
            } else {
                float ra = Math.min(r, al / 2f);
                float rb = Math.min(r, bl / 2f);
                px = v[0] - ax / al * ra;
                py = v[1] - ay / al * ra;
                qx = v[0] + bx / bl * rb;
                qy = v[1] + by / bl * rb;
            }
            int base = 1 + i * 6;
            out[base] = px;
            out[base + 1] = py;
            out[base + 2] = v[0];
            out[base + 3] = v[1];
            out[base + 4] = qx;
            out[base + 5] = qy;
        }
        return out;
    }
}
