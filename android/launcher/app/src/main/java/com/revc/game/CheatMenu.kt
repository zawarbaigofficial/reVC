package com.revc.game

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Slim glass cheat panel on the left edge of the screen.
 *
 * The star opens it. Each cheat is one line and one tap applies it. The panel
 * is part of the game screen (not a dialog), so the game keeps running and the
 * controls outside the panel keep working.
 *
 * The [Cheat.id] values match ApplyCheat() in TouchControls.cpp. Keep this
 * list in sync with that switch when a cheat is added.
 */
class CheatMenu(context: Context, private val onCheat: (Int) -> Unit) : FrameLayout(context) {

    private val density = resources.displayMetrics.density
    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    private val star: TextView
    private val panel: LinearLayout
    private var safeLeft = 0

    init {
        star = TextView(context).apply {
            text = "\u2B50"
            contentDescription = "Open cheats"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            background = glass(dp(20).toFloat())
            setOnClickListener { setOpen(true) }
        }
        panel = buildPanel()
        panel.visibility = GONE

        addView(star, LayoutParams(dp(40), dp(40), Gravity.START or Gravity.TOP))
        addView(panel, LayoutParams(dp(190), LayoutParams.MATCH_PARENT, Gravity.START))
    }

    /** Hidden in menus and cutscenes, where a cheat cannot run. */
    fun setAvailable(available: Boolean) {
        if (!available) setOpen(false)
        visibility = if (available) VISIBLE else GONE
    }

    private fun setOpen(open: Boolean) {
        panel.visibility = if (open) VISIBLE else GONE
        star.visibility = if (open) GONE else VISIBLE
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        post { placeStar() }
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            safeLeft = insets.displayCutout?.safeInsetLeft ?: 0
            post { placeStar() }
        }
        return super.onApplyWindowInsets(insets)
    }

    // Below the radar and above the on-foot buttons on the left side.
    private fun placeStar() {
        (star.layoutParams as LayoutParams).let {
            it.leftMargin = safeLeft + dp(4)
            it.topMargin = (height * 0.23f).toInt()
            star.layoutParams = it
        }
        (panel.layoutParams as LayoutParams).let {
            it.leftMargin = safeLeft
            panel.layoutParams = it
        }
    }

    private fun glass(radius: Float) = GradientDrawable().apply {
        cornerRadius = radius
        setColor(Color.parseColor("#66101426"))
        setStroke(dp(1), Color.parseColor("#40FFFFFF"))
    }

    private fun label(value: String, size: Float, color: String) = TextView(context).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(Color.parseColor(color))
        setShadowLayer(3f, 0f, 1f, Color.BLACK)
    }

    private fun buildPanel(): LinearLayout {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(dp(16).toFloat())
            setPadding(dp(6), dp(4), dp(6), dp(4))
            // Taps between the rows must not reach the game controls below.
            isClickable = true
        }

        val header = label("\u2B50  CHEATS        \u2715", 14f, "#FFFFFFFF").apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            contentDescription = "Close cheats"
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { setOpen(false) }
        }
        box.addView(header, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(36)))

        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        for ((group, items) in CHEATS.groupBy { it.group }) {
            list.addView(label(group, 10f, "#FFB99CFF").apply {
                letterSpacing = 0.12f
                setPadding(dp(8), dp(8), dp(8), dp(2))
            })
            for (cheat in items) list.addView(cheatRow(cheat))
        }
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(list)
        }
        box.addView(scroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        return box
    }

    private fun cheatRow(cheat: Cheat) = label(cheat.name, 13f, "#F2FFFFFF").apply {
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 1
        setPadding(dp(8), 0, dp(8), 0)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(Color.parseColor("#1AFFFFFF"))
        }
        background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#804DE8FF")), shape, null
        )
        layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(34)).apply {
            bottomMargin = dp(2)
        }
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onCheat(cheat.id)
        }
    }

    companion object {
        data class Cheat(val id: Int, val name: String, val group: String)

        val CHEATS: List<Cheat> = listOf(
            // Player
            Cheat(0, "Full health", "PLAYER"),
            Cheat(1, "Full armour", "PLAYER"),
            Cheat(22, "Money", "PLAYER"),
            Cheat(21, "Suicide", "PLAYER"),
            Cheat(51, "Smoke cigarette", "PLAYER"),
            Cheat(52, "Tommy fat", "PLAYER"),
            Cheat(53, "Tommy thin", "PLAYER"),

            // Weapons and police
            Cheat(2, "Weapons: light", "WEAPONS & WANTED"),
            Cheat(3, "Weapons: medium", "WEAPONS & WANTED"),
            Cheat(4, "Weapons: heavy", "WEAPONS & WANTED"),
            Cheat(5, "Weapons for everybody", "WEAPONS & WANTED"),
            Cheat(6, "Remove wanted level", "WEAPONS & WANTED"),
            Cheat(7, "Wanted level up", "WEAPONS & WANTED"),

            // Vehicles
            Cheat(8, "Spawn tank", "VEHICLES"),
            Cheat(23, "Spawn Bloodring Banger A", "VEHICLES"),
            Cheat(24, "Spawn Romero", "VEHICLES"),
            Cheat(25, "Spawn Love Fist", "VEHICLES"),
            Cheat(26, "Spawn Trashmaster", "VEHICLES"),
            Cheat(27, "Spawn Bloodring Banger B", "VEHICLES"),
            Cheat(28, "Spawn Sabre Turbo", "VEHICLES"),
            Cheat(29, "Spawn Caddy", "VEHICLES"),
            Cheat(30, "Spawn Hotring Racer A", "VEHICLES"),
            Cheat(31, "Spawn Hotring Racer B", "VEHICLES"),
            Cheat(18, "Cars fly", "VEHICLES"),
            Cheat(19, "Perfect handling", "VEHICLES"),
            Cheat(36, "Only wheels", "VEHICLES"),
            Cheat(45, "Cars hover (seaways)", "VEHICLES"),

            // Weather and time
            Cheat(10, "Sunny weather", "WEATHER & TIME"),
            Cheat(11, "Extra sunny weather", "WEATHER & TIME"),
            Cheat(12, "Cloudy weather", "WEATHER & TIME"),
            Cheat(13, "Rainy weather", "WEATHER & TIME"),
            Cheat(14, "Foggy weather", "WEATHER & TIME"),
            Cheat(15, "Fast weather", "WEATHER & TIME"),
            Cheat(16, "Fast time", "WEATHER & TIME"),
            Cheat(17, "Slow time", "WEATHER & TIME"),

            // World and traffic
            Cheat(9, "Blow up all cars", "WORLD & TRAFFIC"),
            Cheat(20, "Ladies with guns", "WORLD & TRAFFIC"),
            Cheat(32, "Traffic lights green", "WORLD & TRAFFIC"),
            Cheat(33, "Mad drivers", "WORLD & TRAFFIC"),
            Cheat(34, "Pink cars", "WORLD & TRAFFIC"),
            Cheat(35, "Black cars", "WORLD & TRAFFIC"),
            Cheat(37, "Show chase stat", "WORLD & TRAFFIC"),
            Cheat(38, "Change player", "WORLD & TRAFFIC"),
            Cheat(39, "Mayhem", "WORLD & TRAFFIC"),
            Cheat(40, "Everybody attacks player", "WORLD & TRAFFIC"),
            Cheat(41, "Pick up chicks", "WORLD & TRAFFIC"),
            Cheat(42, "Special cars", "WORLD & TRAFFIC"),
            Cheat(44, "Fanny magnet", "WORLD & TRAFFIC"),
            Cheat(46, "No sea bed", "WORLD & TRAFFIC"),
            Cheat(47, "Water layers", "WORLD & TRAFFIC"),
            Cheat(48, "Kangaroo", "WORLD & TRAFFIC"),
            Cheat(50, "Wall climbing", "WORLD & TRAFFIC"),
            Cheat(43, "Flying fish", "WORLD & TRAFFIC"),
            Cheat(49, "All cars heli", "WORLD & TRAFFIC"),

            // Characters
            Cheat(54, "Play as Lance", "PLAY AS"),
            Cheat(55, "Play as Candy", "PLAY AS"),
            Cheat(56, "Play as Ken", "PLAY AS"),
            Cheat(57, "Play as Hilary", "PLAY AS"),
            Cheat(58, "Play as Jezz", "PLAY AS"),
            Cheat(59, "Play as Phil", "PLAY AS"),
            Cheat(60, "Play as Sonny", "PLAY AS"),
            Cheat(61, "Play as Mercedes", "PLAY AS"),
            Cheat(62, "Play as Dick", "PLAY AS"),
            Cheat(63, "Play as Diaz", "PLAY AS")
        )
    }
}
