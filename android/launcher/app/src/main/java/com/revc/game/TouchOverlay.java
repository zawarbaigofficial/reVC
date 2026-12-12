package com.revc.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLActivity;

/**
 * Simple on-screen controls for phones without a gamepad.
 * Touches on the buttons are sent to the game as key events.
 * Touches outside the buttons are passed to the game surface.
 */
public class TouchOverlay extends View {

    private static final int KEYS[] = {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_ENTER,      // A
            KeyEvent.KEYCODE_SPACE,      // X
            KeyEvent.KEYCODE_ESCAPE,     // B
            KeyEvent.KEYCODE_CTRL_LEFT,  // Y
    };
    private static final String LABELS[] = {"UP", "DN", "LT", "RT", "A", "X", "B", "Y"};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF[] boxes = new RectF[KEYS.length];
    private final boolean[] down = new boolean[KEYS.length];
    // pointer id -> key index, -1 when none
    private final int[] pointerKey = new int[16];

    public TouchOverlay(Context context) {
        super(context);
        for (int i = 0; i < boxes.length; i++)
            boxes[i] = new RectF();
        for (int i = 0; i < pointerKey.length; i++)
            pointerKey[i] = -1;
        paint.setStyle(Paint.Style.FILL);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        float size = Math.max(56f, Math.min(w, h) * 0.13f);
        float pad = size * 0.30f;
        float left = size * 0.6f;
        float top = h - size * 1.6f;

        // D-pad, bottom left
        float cx = left + size + pad;
        float cy = top - size - pad;
        setBox(0, cx - size * 0.5f, cy - size * 1.5f - pad, size, size);
        setBox(1, cx - size * 0.5f, cy + size * 0.5f + pad, size, size);
        setBox(2, cx - size * 1.5f - pad, cy - size * 0.5f, size, size);
        setBox(3, cx + size * 0.5f + pad, cy - size * 0.5f, size, size);

        // Action buttons, bottom right
        float rx = w - size * 2.4f;
        float ry = h - size * 1.5f;
        setBox(4, rx, ry, size, size);                       // A
        setBox(5, rx - size * 1.25f, ry - size * 0.15f, size, size); // X
        setBox(6, rx - size * 0.62f, ry - size * 1.35f, size, size); // B
        setBox(7, rx + size * 0.65f, ry - size * 1.1f, size, size);  // Y
    }

    private void setBox(int index, float x, float y, float w, float h) {
        boxes[index].set(x, y, x + w, y + h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.max(18f, boxes[0].width() * 0.32f));

        for (int i = 0; i < boxes.length; i++) {
            paint.setColor(down[i] ? Color.argb(150, 255, 255, 255) : Color.argb(70, 255, 255, 255));
            canvas.drawRoundRect(boxes[i], boxes[i].width() * 0.28f, boxes[i].width() * 0.28f, paint);
            paint.setColor(Color.argb(190, 0, 0, 0));
            canvas.drawText(LABELS[i], boxes[i].centerX(),
                    boxes[i].centerY() + paint.getTextSize() * 0.36f, paint);
        }
    }

    private int keyAt(float x, float y) {
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i].contains(x, y))
                return i;
        }
        return -1;
    }

    private void setKey(int index, boolean pressed) {
        if (index < 0 || index >= KEYS.length)
            return;
        if (down[index] == pressed)
            return;
        down[index] = pressed;
        if (pressed)
            SDLActivity.onNativeKeyDown(KEYS[index]);
        else
            SDLActivity.onNativeKeyUp(KEYS[index]);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int p = event.getActionIndex();
                int id = event.getPointerId(p);
                int key = keyAt(event.getX(p), event.getY(p));
                if (key >= 0 && id >= 0 && id < pointerKey.length) {
                    pointerKey[id] = key;
                    setKey(key, true);
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_MOVE: {
                boolean handled = false;
                for (int p = 0; p < event.getPointerCount(); p++) {
                    int id = event.getPointerId(p);
                    if (id < 0 || id >= pointerKey.length || pointerKey[id] < 0)
                        continue;
                    int oldKey = pointerKey[id];
                    int newKey = keyAt(event.getX(p), event.getY(p));
                    if (newKey != oldKey) {
                        setKey(oldKey, false);
                        pointerKey[id] = newKey >= 0 ? newKey : -1;
                        setKey(newKey, newKey >= 0);
                    }
                    handled = true;
                }
                return handled;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int p = event.getActionIndex();
                int id = event.getPointerId(p);
                if (id >= 0 && id < pointerKey.length && pointerKey[id] >= 0) {
                    setKey(pointerKey[id], false);
                    pointerKey[id] = -1;
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_CANCEL: {
                for (int i = 0; i < pointerKey.length; i++) {
                    if (pointerKey[i] >= 0) {
                        setKey(pointerKey[i], false);
                        pointerKey[i] = -1;
                    }
                }
                return false;
            }
            default:
                return false;
        }
    }
}
