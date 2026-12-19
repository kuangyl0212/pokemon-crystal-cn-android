package com.hackintosh.crystalrecomp.cn;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLActivity;

/**
 * 屏幕虚拟手柄：消费 {@link ButtonsLayout} 几何与 {@link TouchState} 多点状态机，
 * 把触摸翻译成运行时绑定的 Android 键码（方向键 / Z / X / Enter / Del / Tab）。
 *
 * 按键收发只认 {@link TouchState#pressedMask()}（R15）：本 View 自己记 lastSentMask，
 * 每次状态机调用后比较掩码，0→1 发 keydown，1→0 发 keyup；不维护第二套指针表。
 *
 * 编辑模式：长按 SELECT 进入；期间吞掉全部按键事件、不向 SDL 发键；工具条循环档位 /
 * 重置偏移 / 完成落盘退出；支持整组、十字刚体、单键三类拖动与双击复位。
 */
public final class TouchOverlay extends View {

    private static final int[] KEYCODES = new int[]{
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_Z,
            KeyEvent.KEYCODE_X,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DEL,
            KeyEvent.KEYCODE_TAB,
            KeyEvent.KEYCODE_TAB
    };

    private static final String[] LABELS = new String[]{
            "▲", "▼", "◀", "▶", "A", "B", "START", "SELECT", "R2", "R2"
    };

    private static final int START_ID = 6;
    private static final int SELECT_ID = 7;

    private static final long IDLE_MS = 3000L;
    private static final long GAMEPAD_MS = 1500L;
    private static final long LONG_PRESS_MS = 1500L;
    private static final long DOUBLE_TAP_MS = 300L;
    private static final float LONG_PRESS_SLOP_PX = 24f;
    private static final float TOOLBAR_HEIGHT_RATIO = 0.12f;
    private static final float ALPHA_IDLE = 0.35f;
    private static final float ALPHA_GAMEPAD = 0.15f;
    private static final int TEXT_ALPHA = 210;
    private static final int BAR_ALPHA = 210;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float slopPx;

    // 十字外轮廓 Path 缓存：key = 包围盒 + 外/内圆角，尺寸/档位变化才重建。
    private Path dpadPathCache;
    private float dpadKeyX;
    private float dpadKeyY;
    private float dpadKeyW;
    private float dpadKeyH;
    private float dpadKeyOuter;
    private float dpadKeyInner;

    private final ButtonsLayout layout;
    private ButtonsLayout.Box[] boxes;
    private TouchState touchState;

    /** R15：上一次已下发到 SDL 的按键掩码。 */
    private int lastSentMask = 0;

    /** 编辑态标志：置位后事件在此吞掉、不发键。 */
    private boolean editing = false;

    // 长按（非编辑态）记账：仅 SELECT / START armed。
    private int longPressPointerId = -1;
    private int longPressTarget = -1;
    private float longPressDownX;
    private float longPressDownY;

    // 编辑态拖动记账：dragControl 为 -1 整组，0..9 控件。
    private int dragPointerId = -1;
    private int dragControl = -2;
    private float dragDownX;
    private float dragDownY;
    private float dragLastX;
    private float dragLastY;
    private boolean dragMoved;

    // 双击复位记账（R8）：记录上一次按下的控件与 DOWN 时间戳。
    private int lastTapControl = -1;
    private long lastTapTime = 0L;
    private long tapDownTime = 0L;

    private long idleUntil = SystemClock.uptimeMillis() + IDLE_MS;
    private long gamepadUntil = 0L;

    private final Runnable idleFadeRunnable = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

    private final Runnable gamepadFadeRunnable = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (longPressPointerId < 0) {
                return;
            }
            int target = longPressTarget;
            resetLongPress();
            if (target == SELECT_ID) {
                enterEditMode();
            } else if (target == START_ID) {
                // R5：阈值触发先把当前按住的键补一次 keyup，再循环模式并落盘。
                touchState.cancelAll();
                syncKeys(false);
                layout.cycleMode();
                saveLayout();
                invalidate();
            }
        }
    };

    public TouchOverlay(Context context) {
        super(context);
        setFocusable(false);
        setWillNotDraw(false);

        slopPx = 8f * getResources().getDisplayMetrics().density;

        fillPaint.setStyle(Paint.Style.FILL);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(4f);

        textPaint.setColor(Color.argb(TEXT_ALPHA, 255, 255, 255));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);

        SharedPreferences sp = context.getSharedPreferences("controls", Context.MODE_PRIVATE);
        layout = ButtonsLayout.load(sp.getString("buttons_layout_v1", null));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // 重建状态机前先把仍按住的键抬掉，避免尺寸变化后 native 侧卡键。
        if (lastSentMask != 0) {
            for (int i = 0; i < KEYCODES.length; i++) {
                if ((lastSentMask & (1 << i)) != 0) {
                    SDLActivity.onNativeKeyUp(KEYCODES[i]);
                }
            }
        }
        rebuildBoxes();
        lastSentMask = 0;
        textPaint.setTextSize(h * 0.045f);
        // 初始空闲淡出：构造期 View 未 attach 无法 postDelayed，在首次尺寸就绪后挂一次到期重绘；
        // removeCallbacks 保证多次 onSizeChanged 只留一个待调度任务，非常驻轮询。
        scheduleIdleFade();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (boxes == null || touchState == null) {
            return;
        }
        float alpha = computeAlpha(SystemClock.uptimeMillis());
        int mask = touchState.pressedMask();
        boolean minimal = layout.mode == 2;

        // (1) 十字键（id 0–3）：四臂求并集包围盒，整体画一份，逐框循环里跳过臂。
        drawDpadGroup(canvas, mask, minimal, alpha);

        for (int i = 0; i < boxes.length; i++) {
            ButtonsLayout.Box box = boxes[i];
            boolean pressed = (mask & (1 << i)) != 0;
            if (i < 4) {
                continue;
            }
            if (i == 4 || i == 5 || i == 8 || i == 9) {
                drawFace(canvas, i, box, pressed, minimal, alpha);
            } else {
                drawPill(canvas, i, box, pressed, minimal, alpha);
            }
        }

        if (editing) {
            int w = canvas.getWidth();
            int h = canvas.getHeight();
            float toolbarH = h * TOOLBAR_HEIGHT_RATIO;
            barPaint.setColor(Color.argb(BAR_ALPHA, 25, 25, 25));
            canvas.drawRect(0, 0, w, toolbarH, barPaint);
            float base = toolbarH / 2f - (textPaint.descent() + textPaint.ascent()) * 0.5f;
            textPaint.setColor(Color.WHITE);
            canvas.drawText("尺寸: " + scaleLabel(), w / 6f, base, textPaint);
            canvas.drawText("重置", w / 2f, base, textPaint);
            canvas.drawText("完成", 5f * w / 6f, base, textPaint);
        }
    }

    /** 十字键：四臂并集包围盒 → {@link ControlsArt#planDpad}（本体轮廓 + 轴盘 + 按压楔形）。 */
    private void drawDpadGroup(Canvas canvas, int mask, boolean minimal, float alpha) {
        if (boxes == null || boxes.length < 4) {
            return;
        }
        float x0 = boxes[0].left;
        float y0 = boxes[0].top;
        float x1 = boxes[0].right;
        float y1 = boxes[0].bottom;
        for (int i = 1; i < 4; i++) {
            x0 = Math.min(x0, boxes[i].left);
            y0 = Math.min(y0, boxes[i].top);
            x1 = Math.max(x1, boxes[i].right);
            y1 = Math.max(y1, boxes[i].bottom);
        }
        float[] rect = new float[]{x0, y0, x1 - x0, y1 - y0};
        int pressedArm = -1;
        for (int i = 0; i < 4; i++) {
            if ((mask & (1 << i)) != 0) {
                pressedArm = i;
                break;
            }
        }
        for (ControlsArt.Shape sh : ControlsArt.planDpad(rect, pressedArm)) {
            drawShape(canvas, sh, minimal, alpha);
        }
    }

    /** A/B：{@link ControlsArt#planFace} 产出本体圆 + 字母字形层。 */
    private void drawFace(Canvas canvas, int id, ButtonsLayout.Box box, boolean pressed, boolean minimal,
            float alpha) {
        float[] rect = new float[]{box.left, box.top, box.right - box.left, box.bottom - box.top};
        for (ControlsArt.Shape sh : ControlsArt.planFace(id, rect, pressed)) {
            drawShape(canvas, sh, minimal, alpha);
        }
    }

    /** START/SELECT：GBC pill —— {@link ControlsArt#planPill} 本体，标签在 pill 中心居中。 */
    private void drawPill(Canvas canvas, int id, ButtonsLayout.Box box, boolean pressed, boolean minimal,
            float alpha) {
        float[] rect = new float[]{box.left, box.top, box.right - box.left, box.bottom - box.top};
        for (ControlsArt.Shape sh : ControlsArt.planPill(rect, pressed)) {
            drawShape(canvas, sh, minimal, alpha);
        }

        textPaint.setColor(Color.argb((int) (TEXT_ALPHA * alpha), 255, 255, 255));
        float cx = box.centerX();
        float cy = box.centerY();
        float baseline = cy - (textPaint.descent() + textPaint.ascent()) * 0.5f;
        canvas.drawText(LABELS[id], cx, baseline, textPaint);
    }

    /**
     * 按 Shape 计划光栅化：字形层只画文字；图形层先画暗影副本，再画本体填充与描边。
     * 极简模式（{@code minimal}）下跳过一切填充与暗影，仅保留描边与文字。
     */
    private void drawShape(Canvas canvas, ControlsArt.Shape sh, boolean minimal, float alpha) {
        if (sh.text != null) {
            float savedSize = textPaint.getTextSize();
            int savedColor = textPaint.getColor();
            textPaint.setTextSize(sh.textSize);
            textPaint.setColor(alphaColor(sh.fill, alpha));
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = sh.y + sh.h / 2f - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(sh.text, sh.x + sh.w / 2f, baseline, textPaint);
            textPaint.setTextSize(savedSize);
            textPaint.setColor(savedColor);
            return;
        }

        if (sh.kind == ControlsArt.KIND_DPAD) {
            drawDpadShape(canvas, sh, minimal, alpha);
            return;
        }

        // 圆/圆角矩形暗影不裁剪（对齐参考源 drawKind）：裁剪到 body 矩形会把下移 band 后露出的月牙全部裁掉。
        if (!minimal && sh.shadowDy > 0f && sh.shadowColor != 0) {
            fillPaint.setColor(alphaColor(sh.shadowColor, alpha));
            drawBody(canvas, sh, fillPaint, sh.shadowDy);
        }

        if (!minimal) {
            fillPaint.setColor(alphaColor(sh.fill, alpha));
            drawBody(canvas, sh, fillPaint, 0f);
        }

        if (sh.strokeWidth > 0f) {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(sh.strokeWidth);
            strokePaint.setColor(alphaColor(sh.stroke, alpha));
            drawBody(canvas, sh, strokePaint, 0f);
        }
    }

    /** 圆 / 圆角矩形本体；{@code dy} 为暗影副本的纵向下移量。按 {@link ControlsArt} 的 kind 常量分派。 */
    private void drawBody(Canvas canvas, ControlsArt.Shape sh, Paint paint, float dy) {
        switch (sh.kind) {
            case ControlsArt.KIND_CIRCLE: {
                float rad = Math.min(sh.w, sh.h) / 2f;
                canvas.drawCircle(sh.x + sh.w / 2f, sh.y + sh.h / 2f + dy, rad, paint);
                break;
            }
            case ControlsArt.KIND_RRECT: {
                // 十字按下臂楔形即此 kind（radius = inner）。
                canvas.drawRoundRect(sh.x, sh.y + dy, sh.x + sh.w, sh.y + sh.h + dy, sh.radius, sh.radius, paint);
                break;
            }
            case ControlsArt.KIND_DPAD:
            default:
                // 十字轮廓不经此分派（走 drawDpadShape 的 Path 分支），空兜底。
                break;
        }
    }

    /** 十字外轮廓：暗影按包围盒裁剪下移，再填本体、描边；Path 按包围盒 + 圆角缓存。 */
    private void drawDpadShape(Canvas canvas, ControlsArt.Shape sh, boolean minimal, float alpha) {
        Path p = dpadPath(sh);

        if (!minimal && sh.shadowDy > 0f && sh.shadowColor != 0) {
            fillPaint.setColor(alphaColor(sh.shadowColor, alpha));
            canvas.save();
            canvas.clipRect(sh.x, sh.y, sh.x + sh.w, sh.y + sh.h);
            canvas.translate(0f, sh.shadowDy);
            canvas.drawPath(p, fillPaint);
            canvas.restore();
        }

        if (!minimal) {
            fillPaint.setColor(alphaColor(sh.fill, alpha));
            canvas.drawPath(p, fillPaint);
        }

        if (sh.strokeWidth > 0f) {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(sh.strokeWidth);
            strokePaint.setColor(alphaColor(sh.stroke, alpha));
            canvas.drawPath(p, strokePaint);
        }
    }

    /** 构建（并缓存）十字外轮廓 Path：key = 包围盒 + 外/内圆角，任一变化才重建。 */
    private Path dpadPath(ControlsArt.Shape sh) {
        if (dpadPathCache != null
                && dpadKeyX == sh.x && dpadKeyY == sh.y
                && dpadKeyW == sh.w && dpadKeyH == sh.h
                && dpadKeyOuter == sh.radius && dpadKeyInner == sh.innerRadius) {
            return dpadPathCache;
        }
        float[] outline = ControlsArt.crossOutline(
                new float[]{sh.x, sh.y, sh.w, sh.h}, sh.radius, sh.innerRadius);
        Path p = new Path();
        int n = (int) outline[0];
        for (int i = 0; i < n; i++) {
            int base = 1 + i * 6;
            float sx = outline[base];
            float sy = outline[base + 1];
            float cx = outline[base + 2];
            float cy = outline[base + 3];
            float ex = outline[base + 4];
            float ey = outline[base + 5];
            if (i == 0) {
                p.moveTo(sx, sy);
            } else {
                p.lineTo(sx, sy);
            }
            p.quadTo(cx, cy, ex, ey);
        }
        p.close();
        dpadPathCache = p;
        dpadKeyX = sh.x;
        dpadKeyY = sh.y;
        dpadKeyW = sh.w;
        dpadKeyH = sh.h;
        dpadKeyOuter = sh.radius;
        dpadKeyInner = sh.innerRadius;
        return p;
    }

    /** 把整体 alpha 乘到颜色自带 alpha 上，保留原 RGB（RT 调色板颜色自带 0xC8/0x8C/0x66 等 alpha）。 */
    private static int alphaColor(int color, float alpha) {
        int a = Math.round(Color.alpha(color) * alpha);
        if (a < 0) {
            a = 0;
        } else if (a > 255) {
            a = 255;
        }
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    /** 整体 alpha：编辑态/常显恒 1.0；其余模式空闲淡出，自动模式再叠加手柄淡出（R7 取最小）。 */
    private float computeAlpha(long now) {
        if (editing || layout.mode == 1 || touchState.pressedMask() != 0) {
            return 1f;
        }
        float alpha = 1f;
        if (now >= idleUntil) {
            alpha = Math.min(alpha, ALPHA_IDLE);
        }
        if (layout.mode == 0 && now < gamepadUntil) {
            alpha = Math.min(alpha, ALPHA_GAMEPAD);
        }
        return alpha;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (touchState == null) {
            return false;
        }
        if (editing) {
            return handleEditTouch(event);
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int index = event.getActionIndex();
                int id = event.getPointerId(index);
                float x = event.getX(index);
                float y = event.getY(index);
                int hit = touchState.down(id, x, y);
                if (hit < 0) {
                    // 手势已归属本 View（已有指针按住）：第二指落空白也消费，不发键。
                    return touchState.pressedMask() != 0;
                }
                syncKeys(true);
                resetIdle();
                armLongPress(id, hit, x, y);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    touchState.move(event.getPointerId(i), event.getX(i), event.getY(i));
                }
                checkLongPressSlop(event);
                syncKeys(false);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int index = event.getActionIndex();
                int id = event.getPointerId(index);
                if (id == longPressPointerId) {
                    resetLongPress();
                }
                touchState.up(id);
                syncKeys(false);
                scheduleIdleFade();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                resetLongPress();
                touchState.cancelAll();
                syncKeys(false);
                scheduleIdleFade();
                invalidate();
                return true;
            }
            default:
                return super.onTouchEvent(event);
        }
    }

    // ---- 编辑态手势：只做 MotionEvent 算术与调度，纯逻辑落在 ButtonsLayout ----

    private boolean handleEditTouch(MotionEvent event) {
        int w = getWidth();
        int h = getHeight();
        float toolbarH = h * TOOLBAR_HEIGHT_RATIO;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (dragPointerId >= 0) {
                    return true;
                }
                int index = event.getActionIndex();
                int id = event.getPointerId(index);
                float x = event.getX(index);
                float y = event.getY(index);
                if (y < toolbarH) {
                    handleToolbarTap(x, w);
                    invalidate();
                    return true;
                }
                dragPointerId = id;
                dragControl = hitControl(x, y);
                dragDownX = x;
                dragDownY = y;
                dragLastX = x;
                dragLastY = y;
                dragMoved = false;
                tapDownTime = SystemClock.uptimeMillis();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (dragPointerId < 0) {
                    return true;
                }
                int idx = event.findPointerIndex(dragPointerId);
                if (idx < 0) {
                    return true;
                }
                float x = event.getX(idx);
                float y = event.getY(idx);
                if (Math.hypot(x - dragDownX, y - dragDownY) > LONG_PRESS_SLOP_PX) {
                    dragMoved = true;
                }
                int dDx = ButtonsLayout.pxToPermille(x - dragLastX, w);
                int dDy = ButtonsLayout.pxToPermille(y - dragLastY, h);
                applyDrag(dragControl, dDx, dDy);
                dragLastX = x;
                dragLastY = y;
                rebuildBoxes();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int index = event.getActionIndex();
                int id = event.getPointerId(index);
                if (id == dragPointerId) {
                    finishTap(dragControl, dragMoved, tapDownTime);
                    dragPointerId = -1;
                    dragControl = -2;
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                dragPointerId = -1;
                dragControl = -2;
                invalidate();
                return true;
            }
            default:
                return true;
        }
    }

    private int hitControl(float x, float y) {
        for (int k = 0; k < TouchState.PRIORITY.length; k++) {
            int i = TouchState.PRIORITY[k];
            if (boxes[i].contains(x, y, boxes[i].radius * 0.12f)) {
                return i;
            }
        }
        return -1;
    }

    private void applyDrag(int control, int dDx, int dDy) {
        if (control < 0) {
            layout.addGroupOffset(dDx, dDy);
        } else if (control < 4) {
            layout.addDpadOffset(dDx, dDy);
        } else {
            layout.addKeyOffset(control, dDx, dDy);
        }
    }

    /** R8：同控件两次 ACTION_DOWN 间隔 ≤300ms、两次位移 ≤24px 才复位；拖动中不触发。 */
    private void finishTap(int control, boolean moved, long downTime) {
        if (control >= 0 && !moved && lastTapControl == control
                && downTime - lastTapTime <= DOUBLE_TAP_MS) {
            layout.resetControl(control);
            lastTapControl = -1;
            rebuildBoxes();
        } else if (control >= 0 && !moved) {
            lastTapControl = control;
            lastTapTime = downTime;
        } else {
            lastTapControl = -1;
        }
    }

    /** R12：工具条三段等分；左循环档位，中重置偏移，右完成落盘退出。 */
    private void handleToolbarTap(float x, int w) {
        float third = w / 3f;
        if (x < third) {
            layout.cycleScale();
            rebuildBoxes();
        } else if (x < 2 * third) {
            layout.resetAllOffsets();
            rebuildBoxes();
        } else {
            saveLayout();
            editing = false;
        }
    }

    private String scaleLabel() {
        if (layout.scale == 1250) {
            return "大";
        }
        if (layout.scale == 1500) {
            return "超大";
        }
        return "中";
    }

    private void enterEditMode() {
        // 进编辑第一步：把当前按住的键全部释放干净（cancelAll + syncKeys），再置 editing。
        touchState.cancelAll();
        syncKeys(false);
        editing = true;
        lastTapControl = -1;
        dragPointerId = -1;
        invalidate();
    }

    private void armLongPress(int pointerId, int target, float x, float y) {
        if (target != SELECT_ID && target != START_ID) {
            return;
        }
        resetLongPress();
        longPressPointerId = pointerId;
        longPressTarget = target;
        longPressDownX = x;
        longPressDownY = y;
        postDelayed(longPressRunnable, LONG_PRESS_MS);
    }

    private void checkLongPressSlop(MotionEvent event) {
        if (longPressPointerId < 0) {
            return;
        }
        int idx = event.findPointerIndex(longPressPointerId);
        if (idx < 0) {
            return;
        }
        float dx = event.getX(idx) - longPressDownX;
        float dy = event.getY(idx) - longPressDownY;
        if (Math.hypot(dx, dy) > LONG_PRESS_SLOP_PX) {
            resetLongPress();
        }
    }

    private void resetLongPress() {
        removeCallbacks(longPressRunnable);
        longPressPointerId = -1;
        longPressTarget = -1;
    }

    private void rebuildBoxes() {
        boxes = layout.boxes(getWidth(), getHeight());
        touchState = new TouchState(boxes);
        touchState.setSlopPx(slopPx);
    }

    private void saveLayout() {
        SharedPreferences sp = getContext().getSharedPreferences("controls", Context.MODE_PRIVATE);
        sp.edit().putString("buttons_layout_v1", layout.save()).apply();
    }

    /** R15：按掩码差量发键；haptic 仅在新按下（DOWN 类）时触发一次。 */
    private void syncKeys(boolean haptic) {
        int mask = touchState.pressedMask();
        int nextSentMask = 0;
        for (int i = 0; i < KEYCODES.length; i++) {
            boolean duplicate = false;
            for (int j = 0; j < i; j++) {
                if (KEYCODES[j] == KEYCODES[i]) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) {
                continue;
            }
            boolean pressed = false;
            for (int j = 0; j < KEYCODES.length; j++) {
                if (KEYCODES[j] == KEYCODES[i] && (mask & (1 << j)) != 0) {
                    pressed = true;
                    break;
                }
            }
            if (pressed) {
                nextSentMask |= 1 << i;
            }
            boolean sent = (lastSentMask & (1 << i)) != 0;
            if (pressed && !sent) {
                SDLActivity.onNativeKeyDown(KEYCODES[i]);
                if (haptic) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                }
            } else if (!pressed && sent) {
                SDLActivity.onNativeKeyUp(KEYCODES[i]);
            }
        }
        lastSentMask = nextSentMask;
    }

    /** 手柄输入后 1500ms 内整体压暗到 0.15（自动模式），超时由定时任务重绘恢复。 */
    public void noteGamepadInput() {
        gamepadUntil = SystemClock.uptimeMillis() + GAMEPAD_MS;
        removeCallbacks(gamepadFadeRunnable);
        postDelayed(gamepadFadeRunnable, GAMEPAD_MS);
        invalidate();
    }

    private void resetIdle() {
        idleUntil = SystemClock.uptimeMillis() + IDLE_MS;
        removeCallbacks(idleFadeRunnable);
    }

    private void scheduleIdleFade() {
        idleUntil = SystemClock.uptimeMillis() + IDLE_MS;
        removeCallbacks(idleFadeRunnable);
        postDelayed(idleFadeRunnable, IDLE_MS);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(idleFadeRunnable);
        removeCallbacks(gamepadFadeRunnable);
        removeCallbacks(longPressRunnable);
        super.onDetachedFromWindow();
    }
}
