package com.revc.game

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Start screen with a Vice City sunset look.
 *
 * It shows if the game data, file access and MP3 songs are ready, lets the
 * player pick a graphics mode for their phone, and starts the game on a tap.
 * A physical controller works too: D-Pad moves the focus, A or Cross selects.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var dataValue: TextView
    private lateinit var accessValue: TextView
    private lateinit var mp3Value: TextView
    private lateinit var folderView: TextView
    private lateinit var profileDescription: TextView
    private lateinit var accessButton: Button
    private lateinit var fpsOverlayButton: Button
    private lateinit var startButton: Button
    private val fpsButtons = arrayOfNulls<Button>(2)
    private lateinit var dynResChip: Button
    private lateinit var dynResDescription: TextView
    private val profileButtons = arrayOfNulls<Button>(GameSettings.PROFILE_COUNT)

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        installCrashLogHandler()
        note("LAUNCHER: start screen opened (Kotlin)")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = Color.parseColor("#08031C")
            window.navigationBarColor = Color.parseColor("#05030F")
        }

        val wrapper = FrameLayout(this)
        wrapper.addView(
            ViceBackdropView(this),
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        wrapper.addView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(34), dp(18), dp(26))
        }
        scroll.addView(
            root,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        // --- Header ---------------------------------------------------------
        val badge = TextView(this).apply {
            text = "ANDROID EDITION"
            setTextColor(Color.parseColor("#FFD9F7FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = makePill(Color.parseColor("#3322D3EE"), Color.parseColor("#804DE8FF"))
        }
        root.addView(badge, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })

        root.addView(TextView(this).apply {
            text = "reVC"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 60f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.02f
            gravity = Gravity.CENTER
            setShadowLayer(22f, 0f, 4f, Color.parseColor("#B3FF2E93"))
        })

        root.addView(View(this).apply { background = makeAccentBar() },
            LinearLayout.LayoutParams(dp(72), dp(4)).apply {
                topMargin = dp(2)
                bottomMargin = dp(12)
            })

        root.addView(TextView(this).apply {
            text = "Vice City on your phone"
            setTextColor(COLOR_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
            setShadowLayer(8f, 0f, 2f, Color.parseColor("#99000000"))
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(20) })

        // --- Main glass card ------------------------------------------------
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = makeGlassCard()
        }
        root.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        card.addView(sectionLabel("GAME STATUS"))

        val statusPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(4))
            background = makeGlassPanel()
        }
        card.addView(statusPanel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        dataValue = addStatusRow(statusPanel, "Game data", COLOR_CYAN)
        addDivider(statusPanel)
        accessValue = addStatusRow(statusPanel, "File access", COLOR_AMBER)
        addDivider(statusPanel)
        mp3Value = addStatusRow(statusPanel, "MP3 songs", COLOR_CYAN)

        folderView = TextView(this).apply {
            setTextColor(COLOR_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(dp(4), dp(9), dp(4), 0)
        }
        card.addView(folderView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        // --- Graphics mode --------------------------------------------------
        card.addView(sectionLabel("GRAPHICS MODE"), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(20) })

        val profileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        card.addView(profileRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        for (i in 0 until GameSettings.PROFILE_COUNT) {
            val profile = i
            val chip = Button(this).apply {
                text = GameSettings.getProfileName(profile)
                isAllCaps = true
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.04f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                includeFontPadding = false
                stateListAnimator = null
                isFocusable = true
                setOnClickListener { selectProfile(profile) }
                setOnFocusChangeListener { v, _ ->
                    refreshProfileSelection()
                    animateFocus(v, v.hasFocus())
                }
            }
            profileRow.addView(chip, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                leftMargin = dp(4)
                rightMargin = dp(4)
            })
            profileButtons[i] = chip
        }

        profileDescription = TextView(this).apply {
            setTextColor(COLOR_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(4), dp(9), dp(4), 0)
        }
        card.addView(profileDescription, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        // --- Frame Rate -----------------------------------------------------
        card.addView(sectionLabel("FRAME RATE"), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(20) })

        val fpsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        card.addView(fpsRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        val fpsValues = intArrayOf(30, 60)
        for (i in fpsValues.indices) {
            val fpsVal = fpsValues[i]
            val chip = Button(this).apply {
                text = "$fpsVal FPS"
                isAllCaps = true
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.04f
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                includeFontPadding = false
                stateListAnimator = null
                isFocusable = true
                setOnClickListener { selectFps(fpsVal) }
                setOnFocusChangeListener { v, _ ->
                    refreshProfileSelection()
                    animateFocus(v, v.hasFocus())
                }
            }
            fpsRow.addView(chip, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                leftMargin = dp(4)
                rightMargin = dp(4)
            })
            fpsButtons[i] = chip
        }

        // --- Dynamic Resolution ---------------------------------------------
        card.addView(sectionLabel("DYNAMIC RESOLUTION"), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(20) })

        dynResChip = makeChipButton("", { toggleDynRes() })
        card.addView(dynResChip, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(46)
        ).apply { topMargin = dp(10) })

        dynResDescription = addDescTextView(card).apply {
            text = "Lowers render resolution when frame rate drops and raises it again when there is headroom."
        }

        fpsOverlayButton = Button(this).apply {
            isAllCaps = true
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.05f
            includeFontPadding = false
            setPadding(dp(12), 0, dp(12), 0)
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            isFocusable = true
            background = makeSecondaryButton(false)
            setOnClickListener {
                val newState = !GameSettings.getFpsOverlay(this@MainActivity)
                GameSettings.setFpsOverlay(this@MainActivity, newState)
                refreshFpsOverlayButton()
                note("LAUNCHER: fps overlay=$newState")
            }
            setOnFocusChangeListener { v, _ ->
                background = makeSecondaryButton(v.hasFocus())
                animateFocus(v, v.hasFocus(), 1.03f)
            }
        }
        card.addView(fpsOverlayButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(10) })

        // --- Buttons --------------------------------------------------------
        startButton = Button(this).apply {
            text = "START GAME"
            isAllCaps = true
            setTextColor(COLOR_DARK_TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            includeFontPadding = false
            setPadding(dp(12), 0, dp(12), 0)
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            isFocusable = true
            background = makePrimaryButton(false)
            setOnClickListener { startGame() }
            setOnFocusChangeListener { v, _ ->
                background = makePrimaryButton(v.hasFocus())
                animateFocus(v, v.hasFocus(), 1.04f)
            }
        }
        card.addView(startButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
        ).apply { topMargin = dp(20) })

        accessButton = Button(this).apply {
            text = "GIVE FILE ACCESS"
            isAllCaps = true
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.05f
            includeFontPadding = false
            setPadding(dp(12), 0, dp(12), 0)
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            isFocusable = true
            background = makeSecondaryButton(false)
            setOnClickListener { openAllFilesSettings() }
            setOnFocusChangeListener { v, _ ->
                background = makeSecondaryButton(v.hasFocus())
                animateFocus(v, v.hasFocus(), 1.03f)
            }
        }
        card.addView(accessButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(50)
        ).apply { topMargin = dp(10) })

        // --- Tips -----------------------------------------------------------
        val tipsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = makeGlassPanel()
        }
        root.addView(tipsPanel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        tipsPanel.addView(sectionLabel("HOW TO SET UP"))
        tipsPanel.addView(TextView(this).apply {
            text = "1  Copy the game files to Internal storage/VCDATA.\n" +
                "2  Put your .mp3 songs in VCDATA/MP3.\n" +
                "3  In a car, press RADIO until the MP3 station plays.\n" +
                "4  With a gamepad: D-Pad moves, A selects. Touch controls hide in game."
            setTextColor(COLOR_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, dp(8), 0, 0)
        })

        root.addView(TextView(this).apply {
            text = "Version ${BuildConfig.VERSION_NAME}  •  Kotlin UI  •  Gamepad ready"
            setTextColor(COLOR_DIM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        refreshProfileSelection()
        setContentView(wrapper)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        startButton.post {
            if (startButton.isEnabled && currentFocus == null) {
                startButton.requestFocus()
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_BUTTON_A,
                KeyEvent.KEYCODE_SPACE -> {
                    val focused = currentFocus
                    if (focused is Button && focused.isEnabled && focused.visibility == View.VISIBLE) {
                        focused.performClick()
                        return true
                    }
                }
                KeyEvent.KEYCODE_BUTTON_B -> {
                    // No back action on the start screen.
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun animateFocus(view: View, focused: Boolean, scale: Float = 1.035f) {
        view.animate()
            .scaleX(if (focused) scale else 1f)
            .scaleY(if (focused) scale else 1f)
            .setDuration(110)
            .start()
    }

    private fun selectProfile(profile: Int) {
        // No early return for the already-active profile: re-tapping it must
        // still reset the fps cap to that profile's default (setProfile).
        GameSettings.setProfile(this, profile)
        GameSettings.setFpsCap(this, if (profile == GameSettings.PROFILE_PERFORMANCE) 30 else 60)
        refreshProfileSelection()
        note("LAUNCHER: graphics profile=${GameSettings.getProfileName(profile)}")
    }

    private fun selectFps(fps: Int) {
        GameSettings.setFpsCap(this, fps)
        refreshProfileSelection()
        note("LAUNCHER: fps cap=$fps")
    }

    private fun toggleDynRes() {
        val current = GameSettings.isDynamicResolutionEnabled(this)
        GameSettings.setDynamicResolutionEnabled(this, !current)
        refreshProfileSelection()
        note("LAUNCHER: dynamic resolution=${!current}")
    }

    private fun refreshProfileSelection() {
        val active = GameSettings.getProfile(this)
        for (i in profileButtons.indices) {
            val chip = profileButtons[i] ?: continue
            val selected = i == active
            val focused = chip.hasFocus()
            chip.background = makeProfileChip(selected, focused)
            chip.setTextColor(if (selected && !focused) COLOR_DARK_TEXT else Color.WHITE)
        }
        profileDescription.text = GameSettings.getProfileDescription(active)

        val activeFps = GameSettings.getFpsCap(this)
        val fpsVals = intArrayOf(30, 60)
        for (i in fpsButtons.indices) {
            val chip = fpsButtons[i] ?: continue
            val selected = fpsVals[i] == activeFps
            val focused = chip.hasFocus()
            chip.background = makeProfileChip(selected, focused)
            chip.setTextColor(if (selected && !focused) COLOR_DARK_TEXT else Color.WHITE)
        }

        if (::dynResChip.isInitialized) {
            val dynResActive = GameSettings.isDynamicResolutionEnabled(this)
            val dynResFocused = dynResChip.hasFocus()
            dynResChip.text = if (dynResActive) "ON" else "OFF"
            dynResChip.background = makeProfileChip(dynResActive, dynResFocused)
            dynResChip.setTextColor(if (dynResActive && !dynResFocused) COLOR_DARK_TEXT else Color.WHITE)
        }

        refreshFpsOverlayButton()
    }

    private fun refreshFpsOverlayButton() {
        if (!::fpsOverlayButton.isInitialized) return
        val enabled = GameSettings.getFpsOverlay(this)
        fpsOverlayButton.text = if (enabled) "FPS OVERLAY + FRAME LOG: ON" else "FPS OVERLAY + FRAME LOG: OFF"
        fpsOverlayButton.background = makeSecondaryButton(fpsOverlayButton.hasFocus())
    }

    private fun refresh() {
        val gameDir = GameActivity.getGameDir()
        val hasData = File(gameDir, "data/gta_vc.dat").exists()
        val access = hasFullStorageAccess()

        val mp3Count = countMp3Files(gameDir, 0)
        note(
            "LAUNCHER: version=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) " +
                "folder=$gameDir data=$hasData access=$access mp3=$mp3Count " +
                "profile=${GameSettings.getProfileName(GameSettings.getProfile(this))}"
        )

        dataValue.text = if (hasData) "READY" else "MISSING"
        dataValue.setTextColor(if (hasData) COLOR_GREEN else COLOR_RED)
        accessValue.text = if (access) "ALLOWED" else "NOT ALLOWED"
        accessValue.setTextColor(if (access) COLOR_GREEN else COLOR_AMBER)

        if (mp3Count > 0) {
            mp3Value.text = if (mp3Count == 1) "1 SONG READY" else "$mp3Count SONGS READY"
            mp3Value.setTextColor(COLOR_CYAN)
        } else {
            mp3Value.text = "NONE FOUND"
            mp3Value.setTextColor(COLOR_AMBER)
        }

        folderView.text = "Folder: ${gameDir.absolutePath}"

        accessButton.visibility = if (access) View.GONE else View.VISIBLE
        val canStart = access && hasData
        startButton.isEnabled = canStart
        startButton.alpha = if (canStart) 1f else 0.45f
    }

    private fun addStatusRow(parent: LinearLayout, label: String, dotColor: Int): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(11), 0, dp(11))
        }

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(dotColor)
            }
        }
        row.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)).apply {
            rightMargin = dp(10)
        })

        row.addView(TextView(this).apply {
            text = label
            setTextColor(COLOR_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val value = TextView(this).apply {
            text = "..."
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.04f
            gravity = Gravity.END
        }
        row.addView(value, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        parent.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        return value
    }

    private fun makeChipButton(txt: String, onClick: () -> Unit): Button = Button(this).apply {
        text = txt
        isAllCaps = true
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.04f
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, 0)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        includeFontPadding = false
        stateListAnimator = null
        isFocusable = true
        setOnClickListener { onClick() }
        setOnFocusChangeListener { v, _ ->
            refreshProfileSelection()
            animateFocus(v, v.hasFocus())
        }
    }

    private fun addDescTextView(parent: LinearLayout): TextView {
        val tv = TextView(this).apply {
            setTextColor(COLOR_SOFT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(4), dp(9), dp(4), 0)
        }
        parent.addView(tv, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return tv
    }

    private fun addDivider(parent: LinearLayout) {
        parent.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#22FFFFFF"))
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, maxOf(1, dp(1))
        ))
    }

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(Color.parseColor("#B8FFFFFF"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.16f
    }

    // Counts .mp3 files the same way the game does: files in the game folder,
    // in folders with mp3/music in the name, and in their subfolders.
    private fun countMp3Files(dir: File, depth: Int): Int {
        var count = 0
        val files = dir.listFiles() ?: return 0
        for (f in files) {
            if (f.isDirectory) {
                val n = f.name.lowercase(Locale.US)
                if (n.contains("mp3") || n.contains("music")) {
                    count += countMp3Files(f, 1)
                } else if (depth > 0) {
                    count += countMp3Files(f, depth - 1)
                }
            } else if (f.name.lowercase(Locale.US).endsWith(".mp3")) {
                count++
            }
        }
        return count
    }

    private fun startGame() {
        if (!hasFullStorageAccess()) {
            Toast.makeText(this, "First give the app access to all files.", Toast.LENGTH_LONG).show()
            openAllFilesSettings()
            return
        }
        if (!File(GameActivity.getGameDir(), "data/gta_vc.dat").exists()) {
            Toast.makeText(
                this,
                "No game data in ${GameActivity.getGameDir().absolutePath}",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        note("LAUNCHER: starting the game")
        startActivity(Intent(this, GameActivity::class.java))
    }

    private fun openAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    return
                } catch (ignored: Exception) {
                }
            }
            Toast.makeText(
                this,
                "Open Settings > Apps > reVC Mobile > Special access > All files.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            androidx.core.app.ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ),
                REQUEST_LEGACY_STORAGE_PERMISSION
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun hasFullStorageAccess(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager()
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Writes any app crash to the game folder, so the next report has a reason. */
    private fun installCrashLogHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            writeCrash(error)
            previous?.uncaughtException(thread, error)
        }
    }

    private fun writeCrash(error: Throwable) {
        val dir = GameActivity.getGameDir()
        if (!dir.exists()) {
            dir.mkdirs()
        }
        try {
            PrintWriter(FileWriter(File(dir, "crash_java.txt"), true)).use { out ->
                out.println("[${stamp()}] $error")
                val trace = StringWriter()
                error.printStackTrace(PrintWriter(trace))
                out.println(trace.toString())
            }
        } catch (ignored: Exception) {
        }
    }

    private fun note(line: String) {
        Log.i("reVC", line)
        val dir = GameActivity.getGameDir()
        if (!dir.exists() && !dir.mkdirs()) {
            return
        }
        try {
            FileWriter(File(dir, "app_log.txt"), true).use { out ->
                out.write("[${stamp()}] $line\n")
            }
        } catch (ignored: Exception) {
        }
    }

    private fun stamp(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    private fun dp(value: Int): Int = Math.round(value * resources.displayMetrics.density)

    private fun makeRipple(content: Drawable): Drawable =
        RippleDrawable(ColorStateList.valueOf(Color.parseColor("#66FFFFFF")), content, null)

    private fun makeAccentBar(): Drawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(Color.parseColor("#FF4D9A"), Color.parseColor("#FFFFA24D"))
    ).apply { cornerRadius = dp(2).toFloat() }

    private fun makePill(fill: Int, stroke: Int): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(30).toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    private fun makeGlassCard(): Drawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor("#8C160D36"), Color.parseColor("#7308051A"))
    ).apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(28).toFloat()
        setStroke(dp(1), Color.parseColor("#59FFFFFF"))
    }

    private fun makeGlassPanel(): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(18).toFloat()
        setColor(Color.parseColor("#4D060314"))
        setStroke(dp(1), Color.parseColor("#26FFFFFF"))
    }

    private fun makeProfileChip(selected: Boolean, focused: Boolean): Drawable {
        val d = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            if (selected) {
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
                colors = intArrayOf(Color.parseColor("#FF5FA2"), Color.parseColor("#FFB36B"))
                if (focused) setStroke(dp(3), Color.parseColor("#FFE9FBFF"))
            } else {
                setColor(if (focused) Color.parseColor("#554DE8FF") else Color.parseColor("#33000000"))
                setStroke(dp(if (focused) 2 else 1), if (focused) Color.parseColor("#FFE9FBFF") else Color.parseColor("#40FFFFFF"))
            }
        }
        return makeRipple(d)
    }

    private fun makePrimaryButton(focused: Boolean): Drawable {
        val d = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#6EF2A5"), Color.parseColor("#5BE3FF"))
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            if (focused) setStroke(dp(3), Color.parseColor("#FFE9FBFF"))
        }
        return makeRipple(d)
    }

    private fun makeSecondaryButton(focused: Boolean): Drawable {
        val d = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#99FF4D9A"), Color.parseColor("#99FF8A5B"))
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setStroke(dp(if (focused) 3 else 1), if (focused) Color.parseColor("#FFE9FBFF") else Color.parseColor("#66FFFFFF"))
        }
        return makeRipple(d)
    }

    companion object {
        private const val REQUEST_LEGACY_STORAGE_PERMISSION = 1001
        private val COLOR_GREEN = Color.parseColor("#6EF2A5")
        private val COLOR_RED = Color.parseColor("#FF7A90")
        private val COLOR_AMBER = Color.parseColor("#FFD36B")
        private val COLOR_CYAN = Color.parseColor("#6FE7FF")
        private val COLOR_DARK_TEXT = Color.parseColor("#FF120A2A")
        private val COLOR_SOFT = Color.parseColor("#CCFFFFFF")
        private val COLOR_DIM = Color.parseColor("#99FFFFFF")
    }
}
