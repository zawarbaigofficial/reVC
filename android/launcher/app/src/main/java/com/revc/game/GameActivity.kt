package com.revc.game

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.widget.FrameLayout
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.libsdl.app.SDLActivity
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

/**
 * Game activity.
 *
 * Starts the native engine with the folder that holds the game files on the
 * phone. The launcher looks in Internal storage/VCDATA first and falls back
 * to Internal storage/reVC when the data is already there.
 */
class GameActivity : SDLActivity() {

    companion object {
        const val GAME_FOLDER_NAME: String = BuildConfig.GAME_FOLDER_NAME

        private const val REQUEST_LEGACY_STORAGE_PERMISSION = 1001
        private const val TAG = "reVC"

        @JvmStatic
        fun getGameDir(): File {
            val dir = File(Environment.getExternalStorageDirectory(), GAME_FOLDER_NAME)
            // Fall back to a folder named "reVC" when it already holds the game data.
            if (!File(dir, "data/gta_vc.dat").exists()) {
                val alt = File(Environment.getExternalStorageDirectory(), "reVC")
                if (File(alt, "data/gta_vc.dat").exists()) return alt
            }
            return dir
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val gameDir = getGameDir()
        if (!gameDir.exists()) {
            gameDir.mkdirs()
        }

        if (!hasFullStorageAccess()) {
            requestFullStorageAccess()
            finish()
            return
        }

        ensureGameControllerDb(gameDir)
        applyRenderResolution()

        // Draw the game behind the camera cutout in landscape.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attrs
        }

        // libreVC.so is already loaded by super.onCreate(). The touch view
        // resolves its native methods without a second loadLibrary call.
        val controls = TouchControlsView(this)
        val fill = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        mLayout?.addView(controls, fill)
        mLayout?.addView(controls.cheatMenu, ViewGroup.LayoutParams(fill))

        if (GameSettings.getFpsOverlay(this)) {
            val density = resources.displayMetrics.density
            val margin = (12 * density).toInt()
            val params = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { setMargins(margin, margin, margin, margin) }
            mLayout?.addView(PerfOverlayView(this, gameDir), params)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    /**
     * Draws the game at the resolution of the selected graphics mode and lets
     * Android scale it to the screen. The touch pad stays at full resolution.
     */
    private fun applyRenderResolution() {
        val percent = GameSettings.getRenderScalePercent(this)
        if (percent >= 100) {
            GameSettings.setActiveRenderScale(1.0f)
            return
        }
        applyDynamicRenderScale(percent)
    }

    @Suppress("DEPRECATION")
    fun applyDynamicRenderScale(percent: Int) {
        val runnable = Runnable {
            val holder = mSurface?.holder
            if (holder == null) {
                Log.w(TAG, "Could not set render resolution: surface holder is null")
                return@Runnable
            }

            val targetPercent = percent.coerceIn(35, 100)
            try {
                val metrics = DisplayMetrics()
                windowManager.defaultDisplay.getRealMetrics(metrics)
                val longSide = maxOf(metrics.widthPixels, metrics.heightPixels)
                val shortSide = minOf(metrics.widthPixels, metrics.heightPixels)
                val renderLong = maxOf(320, Math.round(longSide * targetPercent / 100f / 8f) * 8)
                val renderShort = maxOf(240, Math.round(shortSide * targetPercent / 100f / 8f) * 8)
                holder.setFixedSize(renderLong, renderShort)
                GameSettings.setActiveRenderScale(renderLong.toFloat() / longSide.toFloat())
                Log.i(TAG, "Render resolution ${renderLong}x$renderShort ($targetPercent% of ${longSide}x$shortSide)")
            } catch (e: Exception) {
                Log.w(TAG, "Could not set render resolution: $e")
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run()
        } else {
            runOnUiThread(runnable)
        }
    }

    override fun getArguments(): Array<String> = arrayOf(
        "--dir", getGameDir().absolutePath,
        "--fps", GameSettings.getFpsCap(this).toString(),
        "--profile", GameSettings.getProfile(this).toString(),
        "--lod", String.format(Locale.US, "%.2f", GameSettings.getLodScale(this)),
        "--dynres", if (GameSettings.isDynamicResolutionEnabled(this)) "1" else "0",
        "--dynres-min", GameSettings.getDynamicResolutionMinPercent(this).toString(),
        "--dynres-max", GameSettings.getDynamicResolutionMaxPercent(this).toString(),
        "--density",
        String.format(Locale.US, "%.2f", GameSettings.getDensityScale(this)),
        "--perf-overlay",
        if (GameSettings.getFpsOverlay(this)) "1" else "0"
    )

    override fun getLibraries(): Array<String> = arrayOf("SDL2", "openal", "mpg123", "reVC")

    /**
     * Copies the bundled controller mapping database into the game folder
     * when it is missing. This lets SDL2 recognize generic Bluetooth pads.
     */
    private fun ensureGameControllerDb(gameDir: File) {
        val dst = File(gameDir, "gamecontrollerdb.txt")
        if (dst.exists()) return
        try {
            assets.open("gamecontrollerdb.txt").use { input ->
                FileOutputStream(dst).use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                    }
                }
            }
        } catch (e: IOException) {
            // Not critical: the game still works with touch and known pads.
        }
    }

    private fun hasFullStorageAccess(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager()
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestFullStorageAccess() {
        Toast.makeText(
            this,
            "Give the app access to all files and open reVC again.\n" +
                "Copy the game files into: Internal storage/$GAME_FOLDER_NAME",
            Toast.LENGTH_LONG
        ).show()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ),
                REQUEST_LEGACY_STORAGE_PERMISSION
            )
        }
        finish()
    }
}
