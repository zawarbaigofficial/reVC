package com.revc.game

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Full cheat menu, styled for touch and physical controllers.
 *
 * The [Cheat.id] values match nativeApplyCheat() in TouchControls.cpp. Keep
 * this list in sync with that switch when a cheat is added.
 */
object CheatMenu {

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

    fun show(context: Context, onCheat: (Int) -> Unit) {
        val dm = context.resources.displayMetrics
        val density = dm.density
        fun dp(value: Int): Int = (value * density + 0.5f).toInt()

        val dialog = Dialog(context, android.R.style.Theme_Translucent_NoTitleBar)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(12))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FA140B36"), Color.parseColor("#FA050312"))
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.parseColor("#66FF5FA2"))
            }
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        titles.addView(
            TextView(context).apply {
                text = "CHEAT MENU"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.08f
            }
        )
        titles.addView(
            TextView(context).apply {
                text = "64 cheats  •  tap or press A to apply"
                setTextColor(Color.parseColor("#B8FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                letterSpacing = 0.03f
            }
        )
        header.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val close = Button(context).apply {
            text = "✕"
            contentDescription = "Close cheats"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            stateListAnimator = null
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#33FF5FA2"))
                setStroke(dp(1), Color.parseColor("#80FF5FA2"))
            }
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(42), dp(42)).apply {
            marginStart = dp(10)
        })

        panel.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        panel.addView(View(context).apply {
            setBackgroundColor(Color.parseColor("#26FFFFFF"))
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, maxOf(1, dp(1))
        ).apply {
            topMargin = dp(10)
            bottomMargin = dp(6)
        })

        // Scrollable cheat grid
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(8))
        }
        scroll.addView(list, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        var firstButton: Button? = null
        val groups = CHEATS.groupBy { it.group }
        for ((groupName, items) in groups) {
            list.addView(TextView(context).apply {
                text = groupName
                setTextColor(Color.parseColor("#B99CFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.14f
                setPadding(dp(4), dp(8), dp(4), dp(4))
            })

            val grid = GridLayout(context).apply {
                columnCount = 2
                alignmentMode = GridLayout.ALIGN_BOUNDS
                useDefaultMargins = false
            }
            for (cheat in items) {
                val btn = cheatButton(context, cheat.name, ::dp) {
                    try {
                        onCheat(cheat.id)
                        Toast.makeText(context, cheat.name, Toast.LENGTH_SHORT).show()
                    } catch (ignored: UnsatisfiedLinkError) {
                        Toast.makeText(context, "Cheat is not ready yet.", Toast.LENGTH_SHORT).show()
                    }
                    dialog.dismiss()
                }
                if (firstButton == null) firstButton = btn
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
                grid.addView(btn, lp)
            }
            list.addView(grid, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }

        panel.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        panel.addView(TextView(context).apply {
            text = "D-Pad: move   A: apply   B: close"
            setTextColor(Color.parseColor("#99FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            gravity = Gravity.CENTER
            letterSpacing = 0.04f
            setPadding(0, dp(6), 0, 0)
        })

        dialog.setContentView(panel)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.72f }
        }
        dialog.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN &&
                (keyCode == KeyEvent.KEYCODE_BACK ||
                    keyCode == KeyEvent.KEYCODE_BUTTON_B ||
                    keyCode == KeyEvent.KEYCODE_ESCAPE)
            ) {
                dialog.dismiss()
                true
            } else {
                false
            }
        }
        dialog.setOnShowListener {
            val width = minOf((dm.widthPixels * 0.84f).toInt(), dp(620))
            val height = minOf((dm.heightPixels * 0.88f).toInt(), dp(600))
            dialog.window?.setLayout(width, height)
            firstButton?.requestFocus()
        }
        dialog.show()
    }

    private fun cheatButton(
        context: Context,
        label: String,
        dp: (Int) -> Int,
        onClick: () -> Unit
    ): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#EFFFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 2
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(6), 0, dp(6), 0)
            stateListAnimator = null
            isFocusable = true
            isFocusableInTouchMode = true
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(48)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            background = cheatBackground(false, dp)
            setOnFocusChangeListener { _, focused ->
                background = cheatBackground(focused, dp)
                setTextColor(if (focused) Color.WHITE else Color.parseColor("#EFFFFFFF"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun cheatBackground(focused: Boolean, dp: (Int) -> Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            if (focused) {
                setColor(Color.parseColor("#4D4DE8FF"))
                setStroke(dp(2), Color.parseColor("#FF4DE8FF"))
            } else {
                setColor(Color.parseColor("#99120C2E"))
                setStroke(dp(1), Color.parseColor("#4D4DE8FF"))
            }
        }
    }
}
