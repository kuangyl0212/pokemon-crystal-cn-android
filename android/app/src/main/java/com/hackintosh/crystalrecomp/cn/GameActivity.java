package com.hackintosh.crystalrecomp.cn;

import android.os.Bundle;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewGroup;

import org.libsdl.app.SDLActivity;

/**
 * SDL host activity for the recompiled Crystal build.
 *
 * Two jobs on top of plain SDLActivity:
 *  - feed the GBC buttons from the on-screen pad (TouchOverlay)
 *  - translate the handheld's built-in gamepad into those same keys, because
 *    SDL does not map this device's raw BTN_* codes to the runtime's bindings
 *
 * The runtime binds the Game Boy buttons to keyboard scancodes, so both paths
 * end in onNativeKeyDown/onNativeKeyUp with an Android keycode.
 */
public final class GameActivity extends SDLActivity {

    /** D-pad bits currently held down by the analog hat/stick. */
    private int dpadMask = 0;

    /** On-screen pad; fades out while a physical controller is in use. */
    private TouchOverlay touchOverlay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ViewGroup content = findViewById(android.R.id.content);
        if (content != null) {
            touchOverlay = new TouchOverlay(this);
            content.addView(touchOverlay);
        }
    }

    /**
     * Physical controller buttons arrive as Android gamepad keycodes. Map them
     * onto the keycodes the runtime already binds, and swallow the originals so
     * SDL's own (wrong for this device) mapping never sees them.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        final int mapped = mapGamepadButton(event.getKeyCode());
        if (mapped != 0) {
            if (touchOverlay != null) {
                touchOverlay.noteGamepadInput();
            }
            android.util.Log.i("CrystalInput",
                    "pad key " + event.getKeyCode() + " -> " + mapped
                            + (event.getAction() == KeyEvent.ACTION_DOWN ? " down" : " up"));
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (event.getRepeatCount() == 0) {
                    SDLActivity.onNativeKeyDown(mapped);
                }
            } else if (event.getAction() == KeyEvent.ACTION_UP) {
                SDLActivity.onNativeKeyUp(mapped);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private static int mapGamepadButton(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A:      // bottom face button
            case KeyEvent.KEYCODE_BUTTON_X:      // west face button
                return KeyEvent.KEYCODE_Z;       // GBC A
            case KeyEvent.KEYCODE_BUTTON_B:      // right face button
            case KeyEvent.KEYCODE_BUTTON_Y:      // north face button
                return KeyEvent.KEYCODE_X;       // GBC B
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_BUTTON_R1:
                return KeyEvent.KEYCODE_ENTER;   // GBC Start
            case KeyEvent.KEYCODE_BUTTON_SELECT:
            case KeyEvent.KEYCODE_BUTTON_L1:
                return KeyEvent.KEYCODE_DEL;     // GBC Select
            default:
                return 0;
        }
    }

    /**
     * This handheld exposes the D-pad as a hat axis (plus analog sticks), not as
     * DPAD keycodes, so synthesize key presses from the axis values.
     */
    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) != 0
                && event.getAction() == MotionEvent.ACTION_MOVE) {
            float x = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            float y = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
            if (x == 0f && y == 0f) {
                x = event.getAxisValue(MotionEvent.AXIS_X);
                y = event.getAxisValue(MotionEvent.AXIS_Y);
            }
            if (applyDpad(x, y) != 0 && touchOverlay != null) {
                touchOverlay.noteGamepadInput();
            }
            return true;
        }
        return super.onGenericMotionEvent(event);
    }

    private int applyDpad(float x, float y) {
        final float threshold = 0.5f;
        int mask = 0;
        if (x <= -threshold) mask |= 1;   // left
        if (x >= threshold) mask |= 2;    // right
        if (y <= -threshold) mask |= 4;   // up
        if (y >= threshold) mask |= 8;    // down

        final int changed = dpadMask ^ mask;
        if (changed == 0) {
            return 0;
        }
        android.util.Log.i("CrystalInput", "dpad mask " + dpadMask + " -> " + mask);
        if ((changed & 1) != 0) sendKey((mask & 1) != 0, KeyEvent.KEYCODE_DPAD_LEFT);
        if ((changed & 2) != 0) sendKey((mask & 2) != 0, KeyEvent.KEYCODE_DPAD_RIGHT);
        if ((changed & 4) != 0) sendKey((mask & 4) != 0, KeyEvent.KEYCODE_DPAD_UP);
        if ((changed & 8) != 0) sendKey((mask & 8) != 0, KeyEvent.KEYCODE_DPAD_DOWN);
        dpadMask = mask;
        return changed;
    }

    private static void sendKey(boolean down, int keyCode) {
        if (down) {
            SDLActivity.onNativeKeyDown(keyCode);
        } else {
            SDLActivity.onNativeKeyUp(keyCode);
        }
    }
}
