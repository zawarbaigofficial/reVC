package com.revc.game

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.DisplayCutout
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import kotlin.math.min
import kotlin.math.sqrt

/**
 * On-screen virtual gamepad, drawn directly over the SDL surface.
 *
 * Feeds everything into the native side (TouchControls.cpp) exactly as a
 * real SDL_GameController would: left stick, right stick, face buttons,
 * shoulders, triggers, D-Pad and Start/Select. The layout follows what
 * nativeGetGameContext() reports: menu, on foot, in a vehicle or cutscene.
 *
 * A physical controller hides this view, because SDL drives the game directly.
 */
class TouchControlsView(context: Context) : View(context) {

    private external fun nativeSetStick(stick: Int, x: Float, y: Float)
    private external fun nativeSetButton(button: Int, pressed: Boolean)
    private external fun nativeSetMenuMouse(x: Float, y: Float, down: Boolean)
    private external fun nativeSkipCutscene()
    private external fun nativeGetGameContext(): Int
    private external fun nativeIsControllerConnected(): Boolean
    private external fun nativeApplyCheat(cheat: Int)
    private external fun nativeSetAutoAim(enabled: Boolean)

    /** The cheat panel, drawn above this view by GameActivity. */
    val cheatMenu: CheatMenu = CheatMenu(context) { cheat ->
        try {
            nativeApplyCheat(cheat)
        } catch (ignored: UnsatisfiedLinkError) {
        }
    }

    private class Stick(val id: Int, val prefKey: String) {
        var baseRadius = 0f
        var knobRadius = 0f
        val center = PointF()
        val knob = PointF()
        var pointerId = -1
        var visible = true

        // Camera stick: a floating look pad. A finger placed anywhere in the
        // right half of the screen spawns the stick where it lands.
        var isLookPad = false
        val grabZone = RectF()
        val dragOrigin = PointF()
    }

    private class Button(val id: Int, var label: String) {
        var icon: Bitmap? = null
        val hitRect = RectF()
        var roundedRect = false
        var accentColor = COLOR_DEFAULT
        var pointerId = -1
        var pressed = false
        var visible = true
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmpRect = RectF()

    private val leftStick = Stick(STICK_LEFT, "L")
    private val rightStick = Stick(STICK_RIGHT, "R").apply { isLookPad = true }

    // A finger on empty menu space acts as a direct menu pointer, independent
    // of the D-Pad. Both work at the same time.
    private var menuMousePointerId = -1

    private val buttons = arrayOf(
        Button(BTN_CIRCLE, "O"),
        Button(BTN_CROSS, "X"),
        Button(BTN_SQUARE, "□"),
        Button(BTN_TRIANGLE, "△"),
        Button(BTN_L1, "L1"),
        Button(BTN_R1, "R1"),
        Button(BTN_L2, "L2"),
        Button(BTN_R2, "R2"),
        Button(BTN_SELECT, "SELECT"),
        Button(BTN_START, "START"),
        Button(BTN_L3, "L3"),
        Button(BTN_R3, "R3"),
        Button(BTN_DPAD_UP, "↑"),
        Button(BTN_DPAD_DOWN, "↓"),
        Button(BTN_DPAD_LEFT, "←"),
        Button(BTN_DPAD_RIGHT, "→")
    )

    private var width = 0
    private var height = 0
    private var currentContext = CONTEXT_ON_FOOT
    private var baseLabelSize = 0f

    // Notch / punch-hole safe area. In sensorLandscape it can be on either side.
    private var safeLeft = 0
    private var safeTop = 0
    private var safeRight = 0
    private var safeBottom = 0

    private var areaLeft = 0f
    private var areaTop = 0f
    private var areaRight = 0f
    private var areaBottom = 0f

    private val layoutPrefs: SharedPreferences =
        context.getSharedPreferences("touch_controls_layout", Context.MODE_PRIVATE)
    private var editMode = false
    private var selectedButton: Button? = null
    private var selectedStick: Stick? = null
    private val editToggleRect = RectF()
    private val shrinkRect = RectF()
    private val growRect = RectF()
    private val resetRect = RectF()
    private val autoAimRect = RectF()
    private var autoAim = layoutPrefs.getBoolean(KEY_AUTO_AIM, true)

    private val contextPoller = Handler(Looper.getMainLooper())
    private val pollContext = object : Runnable {
        override fun run() {
            var ctx = currentContext
            var controllerConnected = false
            try {
                ctx = nativeGetGameContext()
                controllerConnected = nativeIsControllerConnected()
            } catch (e: UnsatisfiedLinkError) {
                ctx = currentContext
                controllerConnected = false
            }

            // A real gamepad drives pad 0 directly. The virtual pad would be
            // clutter and could fight the physical stick.
            val shouldShow = !controllerConnected
            if (shouldShow != (visibility == VISIBLE)) {
                if (!shouldShow) {
                    releaseAllInput()
                    editMode = false
                    selectedButton = null
                    selectedStick = null
                }
                visibility = if (shouldShow) VISIBLE else GONE
            }

            cheatMenu.setAvailable(ctx == CONTEXT_ON_FOOT || ctx == CONTEXT_VEHICLE)

            if (ctx != currentContext) {
                currentContext = ctx
                releaseAllInput()
                layoutControls()
                invalidate()
            }
            contextPoller.postDelayed(this, 200)
        }
    }

    // Complete button artwork for the action buttons.
    private val icRun: Bitmap? = loadIcon(context, R.drawable.ic_run)
    private val icJump: Bitmap? = loadIcon(context, R.drawable.ic_jump)
    private val icShoot: Bitmap? = loadIcon(context, R.drawable.ic_shoot)
    private val icEnterVehicle: Bitmap? = loadIcon(context, R.drawable.ic_enter_vehicle)
    private val icExitVehicle: Bitmap? = loadIcon(context, R.drawable.ic_exit_vehicle)
    private val icPhone: Bitmap? = loadIcon(context, R.drawable.ic_phone)
    private val icAim: Bitmap? = loadIcon(context, R.drawable.ic_aim)
    private val icCamera: Bitmap? = loadIcon(context, R.drawable.ic_camera)
    private val icAccelerate: Bitmap? = loadIcon(context, R.drawable.ic_accelerate)
    private val icBrake: Bitmap? = loadIcon(context, R.drawable.ic_brake)
    private val icHandbrake: Bitmap? = loadIcon(context, R.drawable.ic_handbrake)
    private val icRadio: Bitmap? = loadIcon(context, R.drawable.ic_radio)
    private val icHorn: Bitmap? = loadIcon(context, R.drawable.ic_horn)

    private fun loadIcon(context: Context, resId: Int): Bitmap? =
        BitmapFactory.decodeResource(context.resources, resId)

    init {
        setWillNotDraw(false)
        sendAutoAim()

        fillPaint.color = Color.WHITE
        strokePaint.color = Color.WHITE
        strokePaint.alpha = 160
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = 3f
        labelPaint.color = Color.WHITE
        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.typeface = Typeface.DEFAULT_BOLD
        labelPaint.setShadowLayer(3f, 0f, 1f, Color.parseColor("#99000000"))
        glowPaint.style = Paint.Style.STROKE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            setOnApplyWindowInsetsListener { _, insets ->
                applyCutoutInsets(insets)
                insets
            }
        }
    }

    private fun applyCutoutInsets(insets: WindowInsets) {
        val cutout: DisplayCutout? = insets.displayCutout
        val left = cutout?.safeInsetLeft ?: 0
        val top = cutout?.safeInsetTop ?: 0
        val right = cutout?.safeInsetRight ?: 0
        val bottom = cutout?.safeInsetBottom ?: 0
        if (left != safeLeft || top != safeTop || right != safeRight || bottom != safeBottom) {
            safeLeft = left
            safeTop = top
            safeRight = right
            safeBottom = bottom
            layoutControls()
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        contextPoller.postDelayed(pollContext, 500)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            rootWindowInsets?.let { applyCutoutInsets(it) }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        contextPoller.removeCallbacks(pollContext)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        width = w
        height = h
        layoutControls()
    }

    private fun b(id: Int): Button = buttons.first { it.id == id }

    private fun layoutControls() {
        if (width == 0 || height == 0) return

        areaLeft = safeLeft.toFloat()
        areaTop = safeTop.toFloat()
        areaRight = (width - safeRight).toFloat()
        areaBottom = (height - safeBottom).toFloat()

        val margin = min(width, height) * 0.06f
        val baseRadius = min(width, height) * 0.15f

        leftStick.baseRadius = baseRadius
        leftStick.knobRadius = baseRadius * 0.45f
        leftStick.center.set(areaLeft + margin + baseRadius, areaBottom - margin - baseRadius)
        applyStickCustomization(leftStick)

        rightStick.baseRadius = baseRadius
        rightStick.knobRadius = baseRadius * 0.45f
        rightStick.center.set(areaRight - margin - baseRadius, areaBottom - margin - baseRadius)
        applyStickCustomization(rightStick)
        val midX = (areaLeft + areaRight) / 2f
        rightStick.grabZone.set(midX, areaTop, areaRight, areaBottom)

        baseLabelSize = baseRadius * 0.3f
        labelPaint.textSize = baseLabelSize

        for (btn in buttons) {
            btn.visible = false
            btn.roundedRect = false
            btn.icon = null
            btn.accentColor = COLOR_DEFAULT
        }

        when (currentContext) {
            CONTEXT_MENU -> layoutMenu(margin, baseRadius)
            CONTEXT_VEHICLE -> layoutVehicle(margin, baseRadius)
            CONTEXT_CUTSCENE -> layoutCutscene()
            else -> layoutOnFoot(margin, baseRadius)
        }

        layoutEditToolbar(baseRadius)
    }

    /** Small toolbar, bottom-center, clear of every context's own controls. */
    private fun layoutEditToolbar(baseRadius: Float) {
        val midX = (areaLeft + areaRight) / 2f
        val toggleH = baseRadius * 0.4f
        val toggleW = baseRadius * if (editMode) 0.75f else 0.55f
        val y = areaBottom - toggleH - 6f
        editToggleRect.set(midX - toggleW / 2f, y, midX + toggleW / 2f, y + toggleH)

        // Auto aim switch, right of the layout toggle (on foot only).
        val aimW = toggleH * 3f
        autoAimRect.set(
            editToggleRect.right + toggleH * 0.3f, y,
            editToggleRect.right + toggleH * 0.3f + aimW, y + toggleH
        )

        if (editMode) {
            val gap = toggleW * 0.35f
            val sideW = toggleH * 1.3f
            shrinkRect.set(editToggleRect.left - gap - sideW, y, editToggleRect.left - gap, y + toggleH)
            growRect.set(editToggleRect.right + gap, y, editToggleRect.right + gap + sideW, y + toggleH)
            resetRect.set(growRect.right + gap, y, growRect.right + gap + sideW * 1.6f, y + toggleH)
        }
    }

    /** Cutscenes: one big skip button. */
    private fun layoutCutscene() {
        leftStick.visible = false
        rightStick.visible = false

        val w = width * 0.2f
        val h = height * 0.09f
        placeRect(
            BTN_CROSS,
            areaRight - w - width * 0.04f, areaBottom - h - height * 0.05f,
            areaRight - width * 0.04f, areaBottom - height * 0.05f
        )
        b(BTN_CROSS).label = "SKIP"
        b(BTN_CROSS).accentColor = COLOR_PINK
    }

    /** Frontend menus: D-Pad, confirm/cancel and Start. No sticks. */
    private fun layoutMenu(margin: Float, baseRadius: Float) {
        leftStick.visible = false
        rightStick.visible = false

        val dCx = areaLeft + margin + baseRadius * 1.1f
        val dCy = areaBottom - margin - baseRadius * 1.1f
        val dR = baseRadius * 0.36f
        val spread = dR * 1.75f
        placeCircle(BTN_DPAD_UP, dCx, dCy - spread, dR)
        placeCircle(BTN_DPAD_DOWN, dCx, dCy + spread, dR)
        placeCircle(BTN_DPAD_LEFT, dCx - spread, dCy, dR)
        placeCircle(BTN_DPAD_RIGHT, dCx + spread, dCy, dR)

        val fCx = areaRight - margin - baseRadius
        val fCy = areaBottom - margin - baseRadius
        placeCircle(BTN_CROSS, fCx, fCy + dR * 1.9f, dR * 1.3f)
        placeCircle(BTN_TRIANGLE, fCx, fCy - dR * 1.9f, dR * 1.3f)

        val midX = (areaLeft + areaRight) / 2f
        placeRect(
            BTN_START, midX - baseRadius * 0.6f, areaTop + margin,
            midX + baseRadius * 0.6f, areaTop + margin + baseRadius * 0.5f
        )

        b(BTN_CROSS).label = "OK"
        b(BTN_CROSS).accentColor = COLOR_GREEN
        b(BTN_TRIANGLE).label = "BACK"
        b(BTN_TRIANGLE).accentColor = COLOR_PINK
        for (id in intArrayOf(BTN_DPAD_UP, BTN_DPAD_DOWN, BTN_DPAD_LEFT, BTN_DPAD_RIGHT)) {
            b(id).accentColor = COLOR_CYAN
        }
        b(BTN_START).accentColor = COLOR_PURPLE
    }

    private fun layoutOnFoot(margin: Float, baseRadius: Float) {
        leftStick.visible = true
        rightStick.visible = true

        b(BTN_CROSS).label = "RUN"
        b(BTN_CROSS).icon = icRun
        b(BTN_SQUARE).label = "JUMP"
        b(BTN_SQUARE).icon = icJump
        b(BTN_CIRCLE).label = "SHOOT"
        b(BTN_CIRCLE).icon = icShoot
        b(BTN_TRIANGLE).label = "ENTER"
        b(BTN_TRIANGLE).icon = icEnterVehicle

        // Face buttons, diamond above the right stick.
        val faceCx = rightStick.center.x
        val faceCy = rightStick.center.y - baseRadius * 2.0f
        val btnR = baseRadius * 0.34f
        val spread = btnR * 1.7f
        placeCircle(BTN_TRIANGLE, faceCx, faceCy - spread, btnR)
        placeCircle(BTN_CROSS, faceCx, faceCy + spread, btnR)
        placeCircle(BTN_SQUARE, faceCx - spread, faceCy, btnR)
        placeCircle(BTN_CIRCLE, faceCx + spread, faceCy, btnR)

        // L1/L2/R1/R2 row above the left stick.
        val shR = baseRadius * 0.3f
        val shGap = shR * 2.5f
        val rowY = leftStick.center.y - baseRadius * 2.05f
        placeCircle(BTN_L2, leftStick.center.x - shGap * 1.5f, rowY, shR)
        placeCircle(BTN_L1, leftStick.center.x - shGap * 0.5f, rowY, shR)
        placeCircle(BTN_R1, leftStick.center.x + shGap * 0.5f, rowY, shR)
        placeCircle(BTN_R2, leftStick.center.x + shGap * 1.5f, rowY, shR)

        b(BTN_L1).label = "PHONE"
        b(BTN_L1).icon = icPhone
        b(BTN_R1).label = "AIM"
        b(BTN_R1).icon = icAim

        // Duck (L3).
        placeCircle(BTN_L3, leftStick.center.x, rowY - shR * 2.2f, shR)
        b(BTN_L3).label = "DUCK"
        b(BTN_L3).accentColor = COLOR_CYAN
        b(BTN_CROSS).accentColor = COLOR_GREEN
        b(BTN_SQUARE).accentColor = COLOR_AMBER
        b(BTN_CIRCLE).accentColor = COLOR_ORANGE
        b(BTN_TRIANGLE).accentColor = COLOR_CYAN
        b(BTN_L1).accentColor = COLOR_PURPLE
        b(BTN_R1).accentColor = COLOR_PINK
        b(BTN_L2).accentColor = COLOR_DEFAULT
        b(BTN_R2).accentColor = COLOR_DEFAULT

        // D-Pad Left/Right for the Long Night edition only.
        if (BuildConfig.IS_LONG_NIGHT_EDITION) {
            placeCircle(BTN_DPAD_LEFT, leftStick.center.x - shR * 2.6f, rowY - shR * 2.2f, shR)
            placeCircle(BTN_DPAD_RIGHT, leftStick.center.x + shR * 2.6f, rowY - shR * 2.2f, shR)
            b(BTN_DPAD_LEFT).label = "←"
            b(BTN_DPAD_RIGHT).label = "→"
        }

        // Look behind (R3).
        placeCircle(BTN_R3, faceCx, faceCy - spread - btnR * 1.9f, shR)
        b(BTN_R3).label = "LOOK\nBACK"
        b(BTN_R3).accentColor = COLOR_PURPLE

        // Camera view (Select), clear of the radar at top-left.
        val camR = baseRadius * 0.32f
        val camCx = maxOf(areaLeft + margin + camR, areaLeft + (areaRight - areaLeft) * 0.24f)
        placeCircle(BTN_SELECT, camCx, areaTop + margin + camR, camR)
        b(BTN_SELECT).label = "CAM"
        b(BTN_SELECT).icon = icCamera
        b(BTN_SELECT).accentColor = COLOR_CYAN

        // Pause (Start), top-right.
        placeRect(
            BTN_START, areaRight - margin - baseRadius * 0.7f, areaTop + margin,
            areaRight - margin, areaTop + margin + baseRadius * 0.35f
        )
        b(BTN_START).label = "≡"
        b(BTN_START).accentColor = COLOR_PURPLE
    }

    private fun layoutVehicle(margin: Float, baseRadius: Float) {
        leftStick.visible = true  // steering
        rightStick.visible = true // camera

        // Big gas/brake pedals, stacked near the right stick.
        val pedalW = baseRadius * 0.9f
        val pedalH = baseRadius * 1.0f
        val px = rightStick.center.x - baseRadius * 2.1f
        placeRect(
            BTN_CROSS, px - pedalW / 2, areaBottom - margin - pedalH,
            px + pedalW / 2, areaBottom - margin
        )
        placeRect(
            BTN_SQUARE, px - pedalW / 2, areaBottom - margin - pedalH * 2.1f,
            px + pedalW / 2, areaBottom - margin - pedalH * 1.1f
        )
        b(BTN_CROSS).label = "GAS"
        b(BTN_CROSS).icon = icAccelerate
        b(BTN_CROSS).accentColor = COLOR_GREEN
        b(BTN_SQUARE).label = "BRAKE"
        b(BTN_SQUARE).icon = icBrake
        b(BTN_SQUARE).accentColor = COLOR_RED

        val btnR = baseRadius * 0.32f
        val faceCx = rightStick.center.x
        val faceCy = rightStick.center.y - baseRadius * 2.1f
        placeCircle(BTN_TRIANGLE, faceCx, faceCy - btnR * 1.6f, btnR)
        placeCircle(BTN_CIRCLE, faceCx, faceCy + btnR * 1.6f, btnR)
        b(BTN_TRIANGLE).label = "EXIT"
        b(BTN_TRIANGLE).icon = icExitVehicle
        b(BTN_TRIANGLE).accentColor = COLOR_CYAN
        b(BTN_CIRCLE).label = "SHOOT"
        b(BTN_CIRCLE).icon = icShoot
        b(BTN_CIRCLE).accentColor = COLOR_ORANGE

        val shR = baseRadius * 0.3f
        val rowY = leftStick.center.y - baseRadius * 1.9f
        placeCircle(BTN_L1, leftStick.center.x - shR * 1.2f, rowY, shR)
        placeCircle(BTN_R1, leftStick.center.x + shR * 1.2f, rowY, shR)
        b(BTN_L1).label = "RADIO"
        b(BTN_L1).icon = icRadio
        b(BTN_L1).accentColor = COLOR_PURPLE
        b(BTN_R1).label = "HANDBRAKE"
        b(BTN_R1).icon = icHandbrake
        b(BTN_R1).accentColor = COLOR_AMBER

        // Drive-by (L2/R2), flanking L1/R1.
        val shGap = shR * 2.5f
        placeCircle(BTN_L2, leftStick.center.x - shGap * 1.5f, rowY, shR)
        placeCircle(BTN_R2, leftStick.center.x + shGap * 1.5f, rowY, shR)
        b(BTN_L2).label = "SHOOT\nLEFT"
        b(BTN_R2).label = "SHOOT\nRIGHT"
        b(BTN_L2).accentColor = COLOR_ORANGE
        b(BTN_R2).accentColor = COLOR_ORANGE

        placeCircle(BTN_L3, leftStick.center.x, rowY - shR * 2.2f, shR)
        b(BTN_L3).label = "HORN"
        b(BTN_L3).icon = icHorn
        b(BTN_L3).accentColor = COLOR_CYAN

        // Sub-missions (R3) in police, ambulance, fire and taxi vehicles.
        placeCircle(BTN_R3, faceCx, faceCy - btnR * 1.6f - shR * 2.2f, shR)
        b(BTN_R3).label = "EXTRA\nMISSION"
        b(BTN_R3).accentColor = COLOR_PURPLE

        val camR = baseRadius * 0.32f
        val camCx = maxOf(areaLeft + margin + camR, areaLeft + (areaRight - areaLeft) * 0.24f)
        placeCircle(BTN_SELECT, camCx, areaTop + margin + camR, camR)
        b(BTN_SELECT).label = "CAM"
        b(BTN_SELECT).icon = icCamera
        b(BTN_SELECT).accentColor = COLOR_CYAN

        placeRect(
            BTN_START, areaRight - margin - baseRadius * 0.7f, areaTop + margin,
            areaRight - margin, areaTop + margin + baseRadius * 0.35f
        )
        b(BTN_START).label = "≡"
        b(BTN_START).accentColor = COLOR_PURPLE
    }

    private fun placeCircle(id: Int, cx: Float, cy: Float, radius: Float) {
        val btn = b(id)
        btn.visible = true
        btn.roundedRect = false
        btn.hitRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        applyButtonCustomization(btn)
    }

    private fun placeRect(id: Int, left: Float, top: Float, right: Float, bottom: Float) {
        val btn = b(id)
        btn.visible = true
        btn.roundedRect = true
        btn.hitRect.set(left, top, right, bottom)
        applyButtonCustomization(btn)
    }

    // --- Layout customization (edit mode) ------------------------------------

    private fun prefKeyBase(controlKey: String): String = "${currentContext}_$controlKey"

    private fun applyButtonCustomization(btn: Button) {
        val key = prefKeyBase("btn${btn.id}")
        val dx = layoutPrefs.getFloat("${key}_dx", 0f)
        val dy = layoutPrefs.getFloat("${key}_dy", 0f)
        val scale = layoutPrefs.getFloat("${key}_scale", 1f)
        if (dx == 0f && dy == 0f && scale == 1f) return

        val cx = btn.hitRect.centerX() + dx
        val cy = btn.hitRect.centerY() + dy
        val w = btn.hitRect.width() * scale
        val h = btn.hitRect.height() * scale
        btn.hitRect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
    }

    private fun applyStickCustomization(s: Stick) {
        val key = prefKeyBase("stick${s.prefKey}")
        val dx = layoutPrefs.getFloat("${key}_dx", 0f)
        val dy = layoutPrefs.getFloat("${key}_dy", 0f)
        val scale = layoutPrefs.getFloat("${key}_scale", 1f)
        s.center.offset(dx, dy)
        s.baseRadius *= scale
        s.knobRadius *= scale
        s.knob.set(s.center.x, s.center.y)
    }

    private fun saveButtonOffset(btn: Button, dx: Float, dy: Float) {
        val key = prefKeyBase("btn${btn.id}")
        val prevDx = layoutPrefs.getFloat("${key}_dx", 0f)
        val prevDy = layoutPrefs.getFloat("${key}_dy", 0f)
        layoutPrefs.edit()
            .putFloat("${key}_dx", prevDx + dx)
            .putFloat("${key}_dy", prevDy + dy)
            .apply()
    }

    private fun saveStickOffset(s: Stick, dx: Float, dy: Float) {
        val key = prefKeyBase("stick${s.prefKey}")
        val prevDx = layoutPrefs.getFloat("${key}_dx", 0f)
        val prevDy = layoutPrefs.getFloat("${key}_dy", 0f)
        layoutPrefs.edit()
            .putFloat("${key}_dx", prevDx + dx)
            .putFloat("${key}_dy", prevDy + dy)
            .apply()
    }

    private fun adjustSelectedScale(delta: Float) {
        val btn = selectedButton
        val stick = selectedStick
        when {
            btn != null -> {
                val key = prefKeyBase("btn${btn.id}")
                val scale = clampScale(layoutPrefs.getFloat("${key}_scale", 1f) + delta)
                layoutPrefs.edit().putFloat("${key}_scale", scale).apply()
            }
            stick != null -> {
                val key = prefKeyBase("stick${stick.prefKey}")
                val scale = clampScale(layoutPrefs.getFloat("${key}_scale", 1f) + delta)
                layoutPrefs.edit().putFloat("${key}_scale", scale).apply()
            }
            else -> return
        }
        layoutControls()
        invalidate()
    }

    private fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    private fun resetCurrentContextLayout() {
        val editor = layoutPrefs.edit()
        val prefix = "${currentContext}_"
        for (k in layoutPrefs.all.keys) {
            if (k.startsWith(prefix)) editor.remove(k)
        }
        editor.apply()
        selectedButton = null
        selectedStick = null
        layoutControls()
        invalidate()
    }

    private fun sendAutoAim() {
        try {
            nativeSetAutoAim(autoAim)
        } catch (ignored: UnsatisfiedLinkError) {
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (leftStick.visible) drawStick(canvas, leftStick)
        if (rightStick.visible) drawStick(canvas, rightStick)

        for (btn in buttons) {
            if (!btn.visible) continue

            val icon = btn.icon
            if (icon != null) {
                drawIconButton(canvas, btn, icon)
            } else {
                drawGlassButton(canvas, btn)
            }

            if (editMode && btn === selectedButton) {
                drawSelectionRing(
                    canvas, btn.hitRect.centerX(), btn.hitRect.centerY(),
                    btn.hitRect.width() / 2f + 10f
                )
            }
        }

        if (editMode) {
            if (leftStick.visible && selectedStick === leftStick) {
                drawSelectionRing(canvas, leftStick.center.x, leftStick.center.y, leftStick.baseRadius + 12f)
            }
            if (rightStick.visible && selectedStick === rightStick) {
                drawSelectionRing(canvas, rightStick.center.x, rightStick.center.y, rightStick.baseRadius + 12f)
            }
        }

        drawEditToolbar(canvas)
    }

    // Reused every frame instead of allocated per button.
    private val iconSrcRect = Rect()
    private val iconDstRect = RectF()
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Text buttons: dark glass with a coloured neon ring. */
    private fun drawGlassButton(canvas: Canvas, btn: Button) {
        val inset = if (btn.pressed) min(btn.hitRect.width(), btn.hitRect.height()) * 0.04f else 0f
        tmpRect.set(btn.hitRect)
        tmpRect.inset(inset, inset)

        val corner = if (btn.roundedRect) min(tmpRect.height() * 0.5f, 34f) else tmpRect.width() / 2f
        val accent = btn.accentColor

        if (btn.pressed) {
            glowPaint.color = withAlpha(accent, 120)
            glowPaint.strokeWidth = 10f
            canvas.drawRoundRect(tmpRect, corner, corner, glowPaint)
        }

        fillPaint.style = Paint.Style.FILL
        fillPaint.color = if (btn.pressed) withAlpha(accent, 170) else COLOR_GLASS
        canvas.drawRoundRect(tmpRect, corner, corner, fillPaint)

        strokePaint.color = if (btn.pressed) Color.WHITE else withAlpha(accent, 215)
        strokePaint.strokeWidth = if (btn.pressed) 3f else 2.5f
        canvas.drawRoundRect(tmpRect, corner, corner, strokePaint)

        // Thin inner highlight gives the glass a soft top edge.
        tmpRect.inset(3f, 3f)
        strokePaint.color = Color.argb(if (btn.pressed) 70 else 34, 255, 255, 255)
        strokePaint.strokeWidth = 1.5f
        canvas.drawRoundRect(tmpRect, maxOf(1f, corner - 3f), maxOf(1f, corner - 3f), strokePaint)
        tmpRect.inset(-3f, -3f)

        labelPaint.color = Color.WHITE
        val maxWidth = (if (btn.roundedRect) tmpRect.width() else tmpRect.width() * 0.78f) - 8f
        drawFittedLabel(canvas, btn.label, tmpRect.centerX(), tmpRect.centerY(), maxWidth, baseLabelSize)
    }

    /** Art buttons draw their own glossy bezel. Pedals add a glass panel. */
    private fun drawIconButton(canvas: Canvas, btn: Button, icon: Bitmap) {
        val inset = if (btn.pressed) min(btn.hitRect.width(), btn.hitRect.height()) * 0.025f else 0f
        tmpRect.set(btn.hitRect)
        tmpRect.inset(inset, inset)
        val cx = tmpRect.centerX()
        val cy = tmpRect.centerY()
        var size = min(tmpRect.width(), tmpRect.height()) * 1.08f

        if (btn.roundedRect) {
            val corner = min(tmpRect.height() * 0.42f, 32f)
            fillPaint.color = if (btn.pressed) {
                withAlpha(btn.accentColor, 86)
            } else {
                Color.parseColor("#73070A1C")
            }
            canvas.drawRoundRect(tmpRect, corner, corner, fillPaint)
            strokePaint.color = withAlpha(btn.accentColor, if (btn.pressed) 245 else 160)
            strokePaint.strokeWidth = if (btn.pressed) 3.5f else 2.5f
            canvas.drawRoundRect(tmpRect, corner, corner, strokePaint)
            size = min(tmpRect.width(), tmpRect.height()) * 0.84f
        }

        if (btn.pressed) {
            glowPaint.color = withAlpha(btn.accentColor, 125)
            glowPaint.strokeWidth = 10f
            canvas.drawCircle(cx, cy, size * 0.54f, glowPaint)
        }

        iconDstRect.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        iconSrcRect.set(0, 0, icon.width, icon.height)
        iconPaint.alpha = if (btn.pressed) 255 else 205 // let the road show through
        canvas.drawBitmap(icon, iconSrcRect, iconDstRect, iconPaint)

        if (btn.pressed) {
            fillPaint.color = Color.argb(55, 255, 255, 255)
            canvas.drawCircle(cx, cy, size * 0.5f, fillPaint)
        }
    }

    private fun drawSelectionRing(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val prevColor = strokePaint.color
        val prevWidth = strokePaint.strokeWidth
        strokePaint.color = Color.YELLOW
        strokePaint.strokeWidth = 5f
        canvas.drawCircle(cx, cy, radius, strokePaint)
        strokePaint.color = prevColor
        strokePaint.strokeWidth = prevWidth
    }

    private fun drawMiniPill(canvas: Canvas, r: RectF, text: String, accent: Int, on: Boolean, textScale: Float) {
        fillPaint.color = if (on) withAlpha(accent, 74) else Color.parseColor("#66070A1C")
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        strokePaint.color = withAlpha(accent, if (on) 235 else 135)
        strokePaint.strokeWidth = if (on) 2.5f else 1.8f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)
        labelPaint.color = if (on) Color.WHITE else Color.parseColor("#D9FFFFFF")
        drawFittedLabel(canvas, text, r.centerX(), r.centerY(), r.width() - 8f, baseLabelSize * textScale)
    }

    private fun drawEditToolbar(canvas: Canvas) {
        drawMiniPill(
            canvas, editToggleRect, if (editMode) "DONE" else "⚙",
            if (editMode) COLOR_PINK else COLOR_CYAN, editMode, 0.8f
        )

        if (!editMode) {
            if (currentContext == CONTEXT_ON_FOOT) {
                drawMiniPill(
                    canvas, autoAimRect, if (autoAim) "AUTO AIM: ON" else "AUTO AIM: OFF",
                    COLOR_PINK, autoAim, 0.7f
                )
            }
            return
        }

        val hasSelection = selectedButton != null || selectedStick != null
        drawMiniPill(canvas, shrinkRect, "-", COLOR_AMBER, hasSelection, 1f)
        drawMiniPill(canvas, growRect, "+", COLOR_AMBER, hasSelection, 1f)
        drawMiniPill(canvas, resetRect, "RESET", COLOR_PINK, true, 0.8f)
    }

    /** Draws possibly multi-line text, shrinking it until it fits maxWidth. */
    private fun drawFittedLabel(
        canvas: Canvas,
        label: String,
        cx: Float,
        cy: Float,
        maxWidth: Float,
        startSize: Float
    ) {
        val lines = label.split("\n")

        var size = startSize
        labelPaint.textSize = size
        var widest = 0f
        for (line in lines) widest = maxOf(widest, labelPaint.measureText(line))

        val minSize = startSize * 0.4f
        while (widest > maxWidth && size > minSize) {
            size -= 2f
            labelPaint.textSize = size
            widest = 0f
            for (line in lines) widest = maxOf(widest, labelPaint.measureText(line))
        }

        val lineHeight = labelPaint.descent() - labelPaint.ascent()
        val totalHeight = lineHeight * lines.size
        var y = cy - totalHeight / 2f - labelPaint.ascent()
        for (line in lines) {
            canvas.drawText(line, cx, y, labelPaint)
            y += lineHeight
        }

        labelPaint.textSize = startSize
    }

    private fun drawStick(canvas: Canvas, s: Stick) {
        val active = s.pointerId != -1
        val base = if (s.isLookPad && active) s.dragOrigin else s.center
        val accent = if (s.id == STICK_LEFT) COLOR_CYAN else COLOR_PINK

        if (active) {
            glowPaint.color = withAlpha(accent, 70)
            glowPaint.strokeWidth = 10f
            canvas.drawCircle(base.x, base.y, s.baseRadius, glowPaint)
        }

        // Outer glass disc with two rings.
        fillPaint.color = if (active) Color.parseColor("#66070A1C") else Color.parseColor("#3D070A1C")
        canvas.drawCircle(base.x, base.y, s.baseRadius, fillPaint)
        strokePaint.color = Color.argb(if (active) 190 else 115, 255, 255, 255)
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(base.x, base.y, s.baseRadius, strokePaint)
        strokePaint.color = withAlpha(accent, if (active) 235 else 125)
        strokePaint.strokeWidth = if (active) 4f else 2.5f
        canvas.drawCircle(base.x, base.y, s.baseRadius * 0.84f, strokePaint)

        if (!active && s.isLookPad) {
            // Resting look pad: small neon crosshair instead of a knob.
            strokePaint.color = withAlpha(accent, 150)
            strokePaint.strokeWidth = 2.5f
            canvas.drawLine(base.x - s.knobRadius * 0.9f, base.y, base.x + s.knobRadius * 0.9f, base.y, strokePaint)
            canvas.drawLine(base.x, base.y - s.knobRadius * 0.9f, base.x, base.y + s.knobRadius * 0.9f, strokePaint)
            fillPaint.color = withAlpha(accent, 150)
            canvas.drawCircle(base.x, base.y, s.knobRadius * 0.36f, fillPaint)
            return
        }

        // Knob: soft shadow, white glass body, neon core and a tiny shine.
        fillPaint.color = Color.argb(95, 0, 0, 0)
        canvas.drawCircle(s.knob.x, s.knob.y + maxOf(2f, s.knobRadius * 0.08f), s.knobRadius, fillPaint)
        fillPaint.color = Color.argb(if (active) 238 else 175, 255, 255, 255)
        canvas.drawCircle(s.knob.x, s.knob.y, s.knobRadius, fillPaint)
        fillPaint.color = withAlpha(accent, if (active) 240 else 165)
        canvas.drawCircle(s.knob.x, s.knob.y, s.knobRadius * 0.52f, fillPaint)
        fillPaint.color = Color.argb(if (active) 160 else 95, 255, 255, 255)
        canvas.drawCircle(s.knob.x - s.knobRadius * 0.28f, s.knob.y - s.knobRadius * 0.28f, s.knobRadius * 0.13f, fillPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val index = event.actionIndex
        val pointerId = event.getPointerId(index)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                handleDown(pointerId, event.getX(index), event.getY(index))

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    handleMove(event.getPointerId(i), event.getX(i), event.getY(i))
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL ->
                handleUp(pointerId)
        }

        invalidate()
        return true
    }

    // Set while a finger drags the selected control in edit mode.
    private var editDragPointerId = -1
    private var dragLastX = 0f
    private var dragLastY = 0f

    private fun handleDown(pointerId: Int, x: Float, y: Float) {
        if (!editMode && currentContext == CONTEXT_ON_FOOT && autoAimRect.contains(x, y)) {
            autoAim = !autoAim
            layoutPrefs.edit().putBoolean(KEY_AUTO_AIM, autoAim).apply()
            sendAutoAim()
            return
        }

        if (editToggleRect.contains(x, y)) {
            editMode = !editMode
            releaseAllInput()
            if (!editMode) {
                selectedButton = null
                selectedStick = null
            }
            layoutControls()
            return
        }

        if (editMode) {
            if (shrinkRect.contains(x, y)) {
                adjustSelectedScale(-0.1f)
                return
            }
            if (growRect.contains(x, y)) {
                adjustSelectedScale(0.1f)
                return
            }
            if (resetRect.contains(x, y)) {
                resetCurrentContextLayout()
                return
            }
            for (btn in buttons) {
                if (btn.visible && btn.hitRect.contains(x, y)) {
                    selectedButton = btn
                    selectedStick = null
                    editDragPointerId = pointerId
                    dragLastX = x
                    dragLastY = y
                    return
                }
            }
            if (leftStick.visible && within(leftStick, x, y)) {
                selectedStick = leftStick
                selectedButton = null
                editDragPointerId = pointerId
                dragLastX = x
                dragLastY = y
                return
            }
            if (rightStick.visible && within(rightStick, x, y)) {
                selectedStick = rightStick
                selectedButton = null
                editDragPointerId = pointerId
                dragLastX = x
                dragLastY = y
                return
            }
            return
        }

        // Buttons win ties over stick hit areas.
        for (btn in buttons) {
            if (btn.visible && btn.pointerId == -1 && btn.hitRect.contains(x, y)) {
                btn.pointerId = pointerId
                setButtonPressed(btn, true)
                if (currentContext == CONTEXT_CUTSCENE && btn.id == BTN_CROSS) {
                    nativeSkipCutscene()
                }
                return
            }
        }
        if (leftStick.visible && leftStick.pointerId == -1 && within(leftStick, x, y)) {
            leftStick.pointerId = pointerId
            updateStick(leftStick, x, y)
            return
        }
        if (rightStick.visible && rightStick.pointerId == -1 && within(rightStick, x, y)) {
            rightStick.pointerId = pointerId
            if (rightStick.isLookPad) {
                beginLookPad(rightStick, x, y)
            } else {
                updateStick(rightStick, x, y)
            }
            return
        }
        if (currentContext == CONTEXT_MENU && menuMousePointerId == -1) {
            menuMousePointerId = pointerId
            sendMenuMouse(x, y, true)
        }
    }

    private fun handleMove(pointerId: Int, x: Float, y: Float) {
        if (editDragPointerId == pointerId) {
            val dx = x - dragLastX
            val dy = y - dragLastY
            dragLastX = x
            dragLastY = y
            selectedButton?.let { btn ->
                btn.hitRect.offset(dx, dy)
                saveButtonOffset(btn, dx, dy)
            } ?: selectedStick?.let { stick ->
                stick.center.offset(dx, dy)
                stick.knob.set(stick.center.x, stick.center.y)
                saveStickOffset(stick, dx, dy)
            }
            return
        }
        if (leftStick.pointerId == pointerId) {
            updateStick(leftStick, x, y)
        } else if (rightStick.pointerId == pointerId) {
            updateStick(rightStick, x, y)
        } else if (menuMousePointerId == pointerId) {
            sendMenuMouse(x, y, true)
        }
    }

    private fun handleUp(pointerId: Int) {
        if (editDragPointerId == pointerId) {
            editDragPointerId = -1
            return
        }
        if (leftStick.pointerId == pointerId) {
            leftStick.pointerId = -1
            leftStick.knob.set(leftStick.center.x, leftStick.center.y)
            nativeSetStick(STICK_LEFT, 0f, 0f)
        }
        if (rightStick.pointerId == pointerId) {
            rightStick.pointerId = -1
            rightStick.knob.set(rightStick.center.x, rightStick.center.y)
            nativeSetStick(STICK_RIGHT, 0f, 0f)
        }
        for (btn in buttons) {
            if (btn.pointerId == pointerId) {
                btn.pointerId = -1
                setButtonPressed(btn, false)
            }
        }
        if (menuMousePointerId == pointerId) {
            menuMousePointerId = -1
            sendMenuMouse(0f, 0f, false)
        }
    }

    /** Maps menu taps from screen pixels to the smaller game render size. */
    private fun sendMenuMouse(x: Float, y: Float, down: Boolean) {
        if (!down) {
            nativeSetMenuMouse(0f, 0f, false)
            return
        }
        val scale = GameSettings.getActiveRenderScale()
        nativeSetMenuMouse(x * scale, y * scale, true)
    }

    /** Called on a context switch so nothing stays pressed from the old layout. */
    private fun releaseAllInput() {
        if (leftStick.pointerId != -1) {
            leftStick.pointerId = -1
            leftStick.knob.set(leftStick.center.x, leftStick.center.y)
            nativeSetStick(STICK_LEFT, 0f, 0f)
        }
        if (rightStick.pointerId != -1) {
            rightStick.pointerId = -1
            rightStick.knob.set(rightStick.center.x, rightStick.center.y)
            nativeSetStick(STICK_RIGHT, 0f, 0f)
        }
        for (btn in buttons) {
            if (btn.pointerId != -1 || btn.pressed) {
                btn.pointerId = -1
                setButtonPressed(btn, false)
            }
        }
        if (menuMousePointerId != -1) {
            menuMousePointerId = -1
            sendMenuMouse(0f, 0f, false)
        }
    }

    private fun setButtonPressed(btn: Button, pressed: Boolean) {
        btn.pressed = pressed
        if (pressed) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        nativeSetButton(btn.id, pressed)
    }

    private fun within(s: Stick, x: Float, y: Float): Boolean {
        if (s.isLookPad) {
            return s.grabZone.contains(x, y)
        }
        val dx = x - s.center.x
        val dy = y - s.center.y
        val r = s.baseRadius * 1.25f
        return dx * dx + dy * dy <= r * r
    }

    /** Look pads only: called on touch-down to spawn the floating stick. */
    private fun beginLookPad(s: Stick, x: Float, y: Float) {
        s.dragOrigin.set(x, y)
        s.knob.set(x, y)
        nativeSetStick(s.id, 0f, 0f)
    }

    private fun updateStick(s: Stick, x: Float, y: Float) {
        val origin = if (s.isLookPad) s.dragOrigin else s.center
        var dx = x - origin.x
        var dy = y - origin.y
        val dist = sqrt(dx * dx + dy * dy)
        val max = s.baseRadius

        if (dist > max) {
            dx = dx / dist * max
            dy = dy / dist * max
        }

        s.knob.set(origin.x + dx, origin.y + dy)
        nativeSetStick(s.id, dx / max, dy / max)
    }

    companion object {
        private const val STICK_LEFT = 0
        private const val STICK_RIGHT = 1

        private const val BTN_CIRCLE = 0
        private const val BTN_CROSS = 1
        private const val BTN_SQUARE = 2
        private const val BTN_TRIANGLE = 3
        private const val BTN_L1 = 4
        private const val BTN_R1 = 5
        private const val BTN_L2 = 6
        private const val BTN_R2 = 7
        private const val BTN_SELECT = 8
        private const val BTN_START = 9
        private const val BTN_L3 = 10
        private const val BTN_R3 = 11
        private const val BTN_DPAD_UP = 12
        private const val BTN_DPAD_DOWN = 13
        private const val BTN_DPAD_LEFT = 14
        private const val BTN_DPAD_RIGHT = 15

        private const val CONTEXT_MENU = 0
        private const val CONTEXT_ON_FOOT = 1
        private const val CONTEXT_VEHICLE = 2
        private const val CONTEXT_CUTSCENE = 3

        private const val KEY_AUTO_AIM = "auto_aim"

        private const val MIN_SCALE = 0.5f
        private const val MAX_SCALE = 1.8f

        // Neon glass palette used by the on-screen pad.
        private val COLOR_DEFAULT = Color.parseColor("#8FD8FF")
        private val COLOR_CYAN = Color.parseColor("#4DE8FF")
        private val COLOR_PINK = Color.parseColor("#FF5FA2")
        private val COLOR_GREEN = Color.parseColor("#6EF2A5")
        private val COLOR_RED = Color.parseColor("#FF6B81")
        private val COLOR_ORANGE = Color.parseColor("#FF9F5A")
        private val COLOR_AMBER = Color.parseColor("#FFD36B")
        private val COLOR_PURPLE = Color.parseColor("#B99CFF")
        private val COLOR_GLASS = Color.parseColor("#8C070A1C")

        private fun withAlpha(color: Int, alpha: Int): Int =
            Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
