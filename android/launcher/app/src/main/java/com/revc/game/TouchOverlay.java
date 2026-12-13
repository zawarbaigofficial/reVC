package com.revc.game;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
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
    private static final String CAPTIONS[] = {
            "", "", "", "",
            "FIRE", "EXIT", "RUN", "JUMP", "WPN", "MENU"
    };

    // Icon drawn inside each button.
    private static final int ICON_UP = 0;
    private static final int ICON_DOWN = 1;
    private static final int ICON_LEFT = 2;
    private static final int ICON_RIGHT = 3;
    private static final int ICON_FIRE = 4;
    private static final int ICON_CAR = 5;
    private static final int ICON_RUN = 6;
    private static final int ICON_JUMP = 7;
    private static final int ICON_GUN = 8;
    private static final int ICON_PAUSE = 9;
    private static final int ICONS[] = {
            ICON_UP, ICON_DOWN, ICON_LEFT, ICON_RIGHT,
            ICON_FIRE, ICON_CAR, ICON_RUN, ICON_JUMP, ICON_GUN, ICON_PAUSE
    };

    private static final int BUTTON_STAR = PAD_KEYS.length;
    private static final int BUTTON_COUNT = PAD_KEYS.length + 1;

    // Vice City colours: dark glass buttons, neon pink for fire, cyan for the rest.
    private static final int COLOR_FILL = 0x8C101018;
    private static final int COLOR_EDGE = 0x99FFFFFF;
    private static final int COLOR_PINK = 0xE6FF2E9B;
    private static final int COLOR_CYAN = 0xE616C8DC;
    private static final int COLOR_AMBER = 0xFFFFC400;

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
    private final Path path = new Path();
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
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        float size = Math.max(46f, Math.min(w, h) * 0.15f);
        float margin = size * 0.5f;

        // ---- D-pad, bottom left: a clean cross of four rounded keys ----
        float arm = size * 0.95f;
        float gap = size * 0.10f;
        float cx = margin + arm * 1.5f + gap;
        float cy = h - margin - arm * 1.5f - gap;

        setCenter(0, cx, cy - arm - gap, arm);   // up
        setCenter(1, cx, cy + arm + gap, arm);   // down
        setCenter(2, cx - arm - gap, cy, arm);   // left
        setCenter(3, cx + arm + gap, cy, arm);   // right

        // ---- Action buttons, bottom right: diamond with a big FIRE ----
        float fireSize = size * 1.35f;
        float fireX = w - margin - fireSize * 0.5f;
        float fireY = h - margin - fireSize * 0.5f;
        float stepX = fireSize * 0.5f + gap + size * 0.5f;

        setCenter(4, fireX, fireY, fireSize);                 // fire
        setCenter(7, fireX, fireY - stepX, size);             // jump
        setCenter(5, fireX - stepX, fireY, size);             // exit
        setCenter(6, fireX - stepX, fireY - stepX, size);     // run
        setCenter(8, fireX - stepX - size - gap, fireY, size * 0.88f); // weapon

        // ---- Small round keys in the top corners ----
        setCenter(9, w - margin - size * 0.55f, margin + size * 0.55f, size * 1.1f);
        setCenter(BUTTON_STAR, margin + size * 0.62f, margin + size * 0.62f, size * 1.24f);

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

        for (int i = 0; i < PAD_KEYS.length; i++) {
            if (padHidden)
                break;
            boolean pressed = down[i];
            int accent = (i == 4) ? COLOR_PINK : COLOR_CYAN;
            boolean round = i >= 4;
            drawButton(canvas, boxes[i], round, pressed, accent);
            drawIcon(canvas, ICONS[i], boxes[i].centerX(), boxes[i].centerY(),
                    boxes[i].width() * 0.5f, pressed ? Color.WHITE : 0xF2FFFFFF);

            String caption = CAPTIONS[i];
            if (!caption.isEmpty())
                drawCaption(canvas, caption, boxes[i]);
        }

        // Star button: opens the cheat list.
        float starSize = boxes[BUTTON_STAR].width();
        if (padHidden) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x66101018);
            canvas.drawCircle(boxes[BUTTON_STAR].centerX(), boxes[BUTTON_STAR].centerY(),
                    starSize * 0.5f, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(down[BUTTON_STAR] ? 0xFFFFE066 : COLOR_AMBER);
        canvas.drawPath(starPath, paint);
    }

    private void drawButton(Canvas canvas, RectF box, boolean round,
                            boolean pressed, int accent) {
        float r = box.width() * 0.5f;

        // Soft shadow below the key.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x40000000);
        if (round)
            canvas.drawCircle(box.centerX(), box.centerY() + r * 0.08f, r, paint);
        else
            canvas.drawRoundRect(new RectF(box.left, box.top + r * 0.08f,
                    box.right, box.bottom + r * 0.08f), r * 0.38f, r * 0.38f, paint);

        paint.setColor(pressed ? (accent & 0x00FFFFFF) | 0xC0000000 : COLOR_FILL);
        if (round)
            canvas.drawCircle(box.centerX(), box.centerY(), r, paint);
        else
            canvas.drawRoundRect(box, r * 0.38f, r * 0.38f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2f, r * 0.055f));
        paint.setColor(pressed ? accent : COLOR_EDGE);
        if (round)
            canvas.drawCircle(box.centerX(), box.centerY(), r - paint.getStrokeWidth(),
                    paint);
        else
            canvas.drawRoundRect(new RectF(box.left + paint.getStrokeWidth(),
                    box.top + paint.getStrokeWidth(),
                    box.right - paint.getStrokeWidth(),
                    box.bottom - paint.getStrokeWidth()),
                    r * 0.34f, r * 0.34f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawCaption(Canvas canvas, String caption, RectF box) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(box.width() * 0.20f);
        paint.setColor(0xB3FFFFFF);
        canvas.drawText(caption, box.centerX(),
                box.bottom + paint.getTextSize() * 1.05f, paint);
    }

    private void drawIcon(Canvas canvas, int icon, float cx, float cy, float r, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);

        switch (icon) {
            case ICON_UP:
                arrow(canvas, cx, cy, r, 0f);
                break;
            case ICON_DOWN:
                arrow(canvas, cx, cy, r, 180f);
                break;
            case ICON_LEFT:
                arrow(canvas, cx, cy, r, 270f);
                break;
            case ICON_RIGHT:
                arrow(canvas, cx, cy, r, 90f);
                break;
            case ICON_FIRE: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, r * 0.10f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawCircle(cx, cy, r * 0.40f, paint);
                float tick = r * 0.62f;
                float inner = r * 0.30f;
                canvas.drawLine(cx, cy - tick, cx, cy - inner, paint);
                canvas.drawLine(cx, cy + inner, cx, cy + tick, paint);
                canvas.drawLine(cx - tick, cy, cx - inner, cy, paint);
                canvas.drawLine(cx + inner, cy, cx + tick, cy, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, r * 0.10f, paint);
                break;
            }
            case ICON_CAR: {
                RectF roof = new RectF(cx - r * 0.34f, cy - r * 0.50f,
                        cx + r * 0.28f, cy - r * 0.16f);
                canvas.drawRoundRect(roof, r * 0.12f, r * 0.12f, paint);
                RectF body = new RectF(cx - r * 0.62f, cy - r * 0.22f,
                        cx + r * 0.62f, cy + r * 0.18f);
                canvas.drawRoundRect(body, r * 0.16f, r * 0.16f, paint);
                canvas.drawCircle(cx - r * 0.34f, cy + r * 0.26f, r * 0.15f, paint);
                canvas.drawCircle(cx + r * 0.34f, cy + r * 0.26f, r * 0.15f, paint);
                break;
            }
            case ICON_RUN: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, r * 0.13f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                float w = r * 0.34f;
                canvas.drawLine(cx - w, cy - r * 0.38f, cx + w * 0.4f, cy, paint);
                canvas.drawLine(cx + w * 0.4f, cy, cx - w, cy + r * 0.38f, paint);
                canvas.drawLine(cx + w * 0.1f, cy - r * 0.38f, cx + w * 1.5f, cy, paint);
                canvas.drawLine(cx + w * 1.5f, cy, cx + w * 0.1f, cy + r * 0.38f, paint);
                break;
            }
            case ICON_JUMP: {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, r * 0.13f));
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(cx, cy + r * 0.30f, cx, cy - r * 0.30f, paint);
                canvas.drawLine(cx - r * 0.26f, cy - r * 0.04f, cx, cy - r * 0.32f, paint);
                canvas.drawLine(cx + r * 0.26f, cy - r * 0.04f, cx, cy - r * 0.32f, paint);
                canvas.drawLine(cx - r * 0.40f, cy + r * 0.44f,
                        cx + r * 0.40f, cy + r * 0.44f, paint);
                break;
            }
            case ICON_GUN: {
                path.reset();
                path.moveTo(cx - r * 0.55f, cy - r * 0.34f);
                path.lineTo(cx + r * 0.55f, cy - r * 0.34f);
                path.lineTo(cx + r * 0.55f, cy - r * 0.06f);
                path.lineTo(cx + r * 0.00f, cy - r * 0.06f);
                path.lineTo(cx - r * 0.14f, cy + r * 0.46f);
                path.lineTo(cx - r * 0.46f, cy + r * 0.46f);
                path.lineTo(cx - r * 0.34f, cy - r * 0.06f);
                path.lineTo(cx - r * 0.55f, cy - r * 0.06f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            }
            case ICON_PAUSE: {
                float bar = r * 0.16f;
                float height = r * 0.44f;
                RectF left = new RectF(cx - r * 0.30f, cy - height,
                        cx - r * 0.30f + bar, cy + height);
                RectF right = new RectF(cx + r * 0.14f, cy - height,
                        cx + r * 0.14f + bar, cy + height);
                canvas.drawRoundRect(left, bar * 0.4f, bar * 0.4f, paint);
                canvas.drawRoundRect(right, bar * 0.4f, bar * 0.4f, paint);
                break;
            }
            default:
                break;
        }
    }

    private void arrow(Canvas canvas, float cx, float cy, float r, float degrees) {
        canvas.save();
        canvas.rotate(degrees, cx, cy);

        float w = r * 0.30f;
        float h = r * 0.34f;
        path.reset();
        path.moveTo(cx, cy - h);
        path.lineTo(cx - w, cy + h * 0.30f);
        path.lineTo(cx + w, cy + h * 0.30f);
        path.close();
        canvas.drawPath(path, paint);

        RectF stem = new RectF(cx - w * 0.34f, cy + h * 0.18f,
                cx + w * 0.34f, cy + h * 0.92f);
        canvas.drawRoundRect(stem, w * 0.20f, w * 0.20f, paint);

        canvas.restore();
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
