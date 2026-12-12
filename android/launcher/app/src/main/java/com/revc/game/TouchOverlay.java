package com.revc.game;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLActivity;

/**
 * On-screen controls for phones without a gamepad.
 *
 * The key codes below are the game's own defaults (src/core/ControllerConfig.cpp):
 *   move / steer .......... arrow keys
 *   attack / fire ......... LEFT CTRL   (PED_FIREWEAPON, optional extra)
 *   enter / exit vehicle .. ENTER       (VEHICLE_ENTER_EXIT)
 *   sprint ................ LEFT SHIFT  (PED_SPRINT, optional extra)
 *   jump / handbrake ...... SPACE       (PED_JUMPING / VEHICLE_HANDBRAKE, optional extra)
 *   next weapon ........... NUM PAD 0   (PED_CYCLE_WEAPON_LEFT)
 *   game menu / pause ..... ESC         (front end menu)
 *
 * Touches that are not on a button go to the game surface unchanged, so the
 * game's own menus keep all of the screen. The star at the top left opens the
 * cheat list; a long press on it hides or shows the pad.
 */
public class TouchOverlay extends View {

    // Order: up, down, left, right, fire, exit, run, jump, weapon, menu.
    private static final int PAD_KEYS[] = {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_NUMPAD_0,
            KeyEvent.KEYCODE_ESCAPE,
    };
    private static final String LABELS[] = {
            "\u25B2", "\u25BC", "\u25C0", "\u25B6",
            "FIRE", "EXIT", "RUN", "JUMP", "WPN", "MENU"
    };

    private static final int BUTTON_STAR = PAD_KEYS.length;
    private static final int BUTTON_COUNT = PAD_KEYS.length + 1;

    // Cheat codes as typed on the PC version. The game reads them as letters.
    private static final String[][] CHEATS = {
            {"Full health", "ASPIRINE"},
            {"Full armour", "PRECIOUSPROTECTION"},
            {"Weapons: light", "THUGSTOOLS"},
            {"Weapons: medium", "PROFESSIONALTOOLS"},
            {"Weapons: heavy", "NUTTERTOOLS"},
            {"Weapons for everybody", "OURGODGIVENRIGHTTOBEARARMS"},
            {"Remove wanted level", "LEAVEMEALONE"},
            {"Wanted level up", "YOUWONTTAKEMEALIVE"},
            {"Spawn tank", "PANZER"},
            {"Blow up all cars", "BIGBANG"},
            {"Sunny weather", "APLEASANTDAY"},
            {"Rainy weather", "CATSANDDOGS"},
            {"Foggy weather", "CANTSEEATHING"},
            {"Fast time", "ONSPEED"},
            {"Slow time", "BOOOOOORING"},
            {"Cars fly", "COMEFLYWITHME"},
            {"Perfect handling", "GRIPISEVERYTHING"},
            {"Ladies with guns", "CHICKSWITHGUNS"},
            {"Suicide", "ICANTTAKEITANYMORE"},
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF[] boxes = new RectF[BUTTON_COUNT];
    private final boolean[] down = new boolean[BUTTON_COUNT];
    private final int[] pointerButton = new int[16];
    private final Path starPath = new Path();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean padHidden;
    private long starDownAt;

    public TouchOverlay(Context context) {
        super(context);
        for (int i = 0; i < boxes.length; i++)
            boxes[i] = new RectF();
        for (int i = 0; i < pointerButton.length; i++)
            pointerButton[i] = -1;
        paint.setStyle(Paint.Style.FILL);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        float size = Math.max(54f, Math.min(w, h) * 0.125f);
        float gap = size * 0.16f;

        // D-pad, bottom left.
        float padLeft = size * 0.45f;
        float cx = padLeft + size * 1.5f + gap;
        float cy = h - size * 1.5f - gap;
        setCenter(0, cx, cy - size - gap, size);   // up
        setCenter(1, cx, cy + size + gap, size);   // down
        setCenter(2, cx - size - gap, cy, size);   // left
        setCenter(3, cx + size + gap, cy, size);   // right

        // Action buttons, bottom right.
        float ax = w - size * 2.3f;
        float ay = h - size * 1.9f;
        setCenter(4, ax + size * 0.62f, ay + size * 0.62f, size * 1.15f); // fire
        setCenter(5, ax - size * 0.62f, ay + size * 0.62f, size);         // exit
        setCenter(6, ax - size * 0.62f, ay - size * 0.62f, size);         // run
        setCenter(7, ax + size * 0.62f, ay - size * 0.62f, size);         // jump
        setCenter(8, ax - size * 0.62f, ay - size * 2.05f, size * 0.85f); // weapon

        // Menu button, top right.
        setCenter(9, w - size * 0.95f, size * 0.85f, size * 0.9f);

        // Star (cheats), top left.
        setCenter(BUTTON_STAR, size * 0.85f, size * 0.85f, size * 1.05f);

        buildStar(boxes[BUTTON_STAR]);
    }

    private void setCenter(int index, float cx, float cy, float size) {
        float half = size * 0.5f;
        boxes[index].set(cx - half, cy - half, cx + half, cy + half);
    }

    private void buildStar(RectF box) {
        starPath.reset();
        float cx = box.centerX();
        float cy = box.centerY();
        float outer = box.width() * 0.5f;
        float inner = outer * 0.45f;
        for (int i = 0; i < 10; i++) {
            double angle = Math.PI / 2.0 + i * Math.PI / 5.0;
            float r = (i % 2 == 0) ? outer : inner;
            float x = cx + (float) (Math.cos(angle) * r);
            float y = cy - (float) (Math.sin(angle) * r);
            if (i == 0)
                starPath.moveTo(x, y);
            else
                starPath.lineTo(x, y);
        }
        starPath.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < PAD_KEYS.length; i++) {
            if (padHidden)
                break;
            float width = boxes[i].width();
            paint.setTextSize(width * (i < 4 ? 0.44f : 0.26f));

            paint.setColor(down[i] ? Color.argb(150, 255, 255, 255) : Color.argb(60, 255, 255, 255));
            canvas.drawRoundRect(boxes[i], width * 0.25f, width * 0.25f, paint);

            paint.setColor(Color.argb(210, 255, 255, 255));
            canvas.drawText(LABELS[i], boxes[i].centerX(),
                    boxes[i].centerY() + paint.getTextSize() * 0.36f, paint);
        }

        // Star button: opens the cheat list.
        float starWidth = boxes[BUTTON_STAR].width();
        paint.setColor(Color.argb(down[BUTTON_STAR] ? 190 : 120, 255, 200, 0));
        if (padHidden) {
            canvas.drawCircle(boxes[BUTTON_STAR].centerX(), boxes[BUTTON_STAR].centerY(),
                    starWidth * 0.5f, paint);
        }
        canvas.drawPath(starPath, paint);
    }

    private int buttonAt(float x, float y) {
        if (boxes[BUTTON_STAR].contains(x, y))
            return BUTTON_STAR;
        if (padHidden)
            return -1;
        for (int i = 0; i < PAD_KEYS.length; i++) {
            if (boxes[i].contains(x, y))
                return i;
        }
        return -1;
    }

    private void setButton(int index, boolean pressed) {
        if (index < 0 || index >= PAD_KEYS.length)
            return;
        if (down[index] == pressed)
            return;
        down[index] = pressed;
        if (pressed)
            SDLActivity.onNativeKeyDown(PAD_KEYS[index]);
        else
            SDLActivity.onNativeKeyUp(PAD_KEYS[index]);
        invalidate();
    }

    private void releaseAll() {
        for (int i = 0; i < PAD_KEYS.length; i++)
            setButton(i, false);
        for (int i = 0; i < pointerButton.length; i++)
            pointerButton[i] = -1;
        down[BUTTON_STAR] = false;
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
                int button = buttonAt(event.getX(p), event.getY(p));
                if (button < 0 || id < 0 || id >= pointerButton.length)
                    return false; // Not a button: give the touch to the game.
                pointerButton[id] = button;
                if (button == BUTTON_STAR) {
                    starDownAt = SystemClock.uptimeMillis();
                    down[BUTTON_STAR] = true;
                    invalidate();
                } else {
                    setButton(button, true);
                }
                return true;
            }

            case MotionEvent.ACTION_MOVE: {
                boolean handled = false;
                for (int p = 0; p < event.getPointerCount(); p++) {
                    int id = event.getPointerId(p);
                    if (id < 0 || id >= pointerButton.length || pointerButton[id] < 0)
                        continue;
                    handled = true;
                    int oldButton = pointerButton[id];
                    int newButton = buttonAt(event.getX(p), event.getY(p));
                    if (newButton == oldButton)
                        continue;
                    if (oldButton == BUTTON_STAR) {
                        down[BUTTON_STAR] = false;
                    } else {
                        setButton(oldButton, false);
                    }
                    pointerButton[id] = newButton;
                    if (newButton == BUTTON_STAR) {
                        down[BUTTON_STAR] = true;
                    } else {
                        setButton(newButton, true);
                    }
                }
                if (handled)
                    invalidate();
                return handled;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int p = event.getActionIndex();
                int id = event.getPointerId(p);
                if (id < 0 || id >= pointerButton.length || pointerButton[id] < 0)
                    return false;
                int button = pointerButton[id];
                pointerButton[id] = -1;
                if (button == BUTTON_STAR) {
                    down[BUTTON_STAR] = false;
                    invalidate();
                    if (boxes[BUTTON_STAR].contains(event.getX(p), event.getY(p))) {
                        if (SystemClock.uptimeMillis() - starDownAt > 600L)
                            togglePad();
                        else
                            showCheats();
                    }
                } else {
                    setButton(button, false);
                }
                return true;
            }

            case MotionEvent.ACTION_CANCEL: {
                releaseAll();
                return false;
            }

            default:
                return false;
        }
    }

    /** Hide or show the pad. The star stays in place. */
    public void togglePad() {
        padHidden = !padHidden;
        releaseAll();
        invalidate();
    }

    private void showCheats() {
        final String[] names = new String[CHEATS.length];
        for (int i = 0; i < CHEATS.length; i++)
            names[i] = CHEATS[i][0];

        AlertDialog dialog = new AlertDialog.Builder(getContext(),
                android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Cheats")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        typeCheat(CHEATS[which][1]);
                    }
                })
                .setNegativeButton("Close", null)
                .create();
        dialog.show();
    }

    /**
     * Types a cheat code as key presses. The game reads the letters from its
     * keyboard queue, so this uses the normal input path.
     */
    private void typeCheat(final String code) {
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c < 'A' || c > 'Z')
                continue;
            final int keyCode = KeyEvent.KEYCODE_A + (c - 'A');
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    SDLActivity.onNativeKeyDown(keyCode);
                    SDLActivity.onNativeKeyUp(keyCode);
                }
            }, i * 80L);
        }
    }
}
