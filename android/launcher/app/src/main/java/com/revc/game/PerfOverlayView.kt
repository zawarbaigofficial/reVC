package com.revc.game

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.widget.TextView
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PerfOverlayView(context: Context, private val logDir: File) : TextView(context) {

    private val handler = Handler(Looper.getMainLooper())
    private var pollCount = 0
    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val logFile = File(logDir, "frametime_log.txt")

    private val pollRunnable = object : Runnable {
        override fun run() {
            val stats = try {
                nativeGetPerfStats()
            } catch (e: Exception) {
                "FPS --"
            } catch (e: UnsatisfiedLinkError) {
                "FPS --"
            }

            text = stats

            pollCount++
            if (pollCount % 10 == 0) {
                try {
                    val timestamp = dateFormat.format(Date())
                    FileWriter(logFile, true).use { fw ->
                        PrintWriter(fw).use { pw ->
                            Log.i("reVC", stats)
                            pw.println("[$timestamp] $stats")
                        }
                    }
                } catch (ignored: Exception) {
                }
            }

            handler.postDelayed(this, 500)
        }
    }

    init {
        setTextColor(Color.WHITE)
        typeface = Typeface.MONOSPACE
        setTypeface(typeface, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        isClickable = false
        isFocusable = false
        val density = resources.displayMetrics.density
        val padH = (8 * density).toInt()
        val padV = (5 * density).toInt()
        setPadding(padH, padV, padH, padV)
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 6f * density
            setColor(Color.argb(128, 0, 0, 0))
        }
        text = "FPS --"
    }

    private external fun nativeGetPerfStats(): String

    override fun onAttachedToWindow() { super.onAttachedToWindow(); handler.post(pollRunnable) }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); handler.removeCallbacks(pollRunnable) }
}
