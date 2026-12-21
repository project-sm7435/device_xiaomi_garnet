/*
 * Copyright (C) 2025 kenway214
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.gamebar

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.preference.PreferenceManager
import java.io.BufferedReader
import java.io.FileReader
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class GameBar private constructor(private val mContext: Context) {

    private val mWindowManager: WindowManager =
        mContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mHandler = Handler(Looper.getMainLooper())

    private var mOverlayView: View? = null
    private var mRootLayout: LinearLayout? = null
    private var mLayoutParams: WindowManager.LayoutParams? = null
    private var mIsShowing = false

    private var mTextSizeSp = 16
    private var mBackgroundAlpha = 128
    private var mCornerRadius = 16
    private var mPaddingDp = 12
    private var mTitleColorHex = "#FFFFFF"
    private var mValueColorHex = "#FFFFFF"
    private var mOverlayFormat = "full"
    private var mPosition = "top_left"
    private var mSplitMode = "stacked"
    private var mUpdateIntervalMs = 1000
    private var mDraggable = false

    private var mShowBatteryTemp = false
    private var mShowCpuUsage = false
    private var mShowCpuClock = false
    private var mShowCpuTemp = false
    private var mShowRam = false
    private var mShowFps = false

    private var mShowGpuUsage = false
    private var mShowGpuClock = false
    private var mShowGpuTemp = false

    private var mLongPressEnabled = false
    private var mLongPressThresholdMs = 1000L
    private var mPressActive = false
    private var mDownX = 0f
    private var mDownY = 0f

    private var mGestureDetector: GestureDetector? = null
    private var mDoubleTapCaptureEnabled = false
    private var mSingleTapToggleEnabled = false
    private val mBgDrawable = GradientDrawable()

    private var mItemSpacingDp = 8

    private var mShowRamSpeed = false
    private var mShowRamTemp = false

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    private val mLongPressRunnable = Runnable {
        if (mPressActive) {
            openOverlaySettings()
            mPressActive = false
        }
    }

    private val mUpdateRunnable = object : Runnable {
        override fun run() {
            if (mIsShowing) {
                updateStats()
                mHandler.postDelayed(this, mUpdateIntervalMs.toLong())
            }
        }
    }

    init {
        applyBackgroundStyle()

        mGestureDetector = GestureDetector(mContext, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (mDoubleTapCaptureEnabled) {
                    if (GameDataExport.getInstance().isCapturing()) {
                        GameDataExport.getInstance().stopCapture()
                        Toast.makeText(mContext, "Capture Stopped", Toast.LENGTH_SHORT).show()
                    } else {
                        GameDataExport.getInstance().startCapture()
                        Toast.makeText(mContext, "Capture Started", Toast.LENGTH_SHORT).show()
                    }
                    return true
                }
                return super.onDoubleTap(e)
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (mSingleTapToggleEnabled) {
                    mOverlayFormat = if ("full" == mOverlayFormat) "minimal" else "full"
                    PreferenceManager.getDefaultSharedPreferences(mContext)
                        .edit()
                        .putString("game_bar_format", mOverlayFormat)
                        .apply()
                    Toast.makeText(mContext, "Overlay Format: $mOverlayFormat", Toast.LENGTH_SHORT).show()
                    updateStats()
                    return true
                }
                return super.onSingleTapConfirmed(e)
            }
        })
    }

    fun applyPreferences() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(mContext)

        mShowFps = prefs.getBoolean("game_bar_fps_enable", false)
        mShowBatteryTemp = prefs.getBoolean("game_bar_temp_enable", false)
        mShowCpuUsage = prefs.getBoolean("game_bar_cpu_usage_enable", false)
        mShowCpuClock = prefs.getBoolean("game_bar_cpu_clock_enable", false)
        mShowCpuTemp = prefs.getBoolean("game_bar_cpu_temp_enable", false)
        mShowRam = prefs.getBoolean("game_bar_ram_enable", false)

        mShowGpuUsage = prefs.getBoolean("game_bar_gpu_usage_enable", false)
        mShowGpuClock = prefs.getBoolean("game_bar_gpu_clock_enable", false)
        mShowGpuTemp = prefs.getBoolean("game_bar_gpu_temp_enable", false)

        mDoubleTapCaptureEnabled = prefs.getBoolean("game_bar_doubletap_capture", false)
        mSingleTapToggleEnabled = prefs.getBoolean("game_bar_single_tap_toggle", false)

        mShowRamSpeed = prefs.getBoolean("game_bar_ram_speed_enable", false)
        mShowRamTemp = prefs.getBoolean("game_bar_ram_temp_enable", false)

        updateSplitMode(prefs.getString("game_bar_split_mode", "stacked") ?: "stacked")
        updateTextSize(prefs.getInt("game_bar_text_size", 16))
        updateBackgroundAlpha(prefs.getInt("game_bar_background_alpha", 128))
        updateCornerRadius(prefs.getInt("game_bar_corner_radius", 16))
        updatePadding(prefs.getInt("game_bar_padding", 12))
        updateTitleColor(prefs.getString("game_bar_title_color", "#FFFFFF") ?: "#FFFFFF")
        updateValueColor(prefs.getString("game_bar_value_color", "#4CAF50") ?: "#4CAF50")
        updateOverlayFormat(prefs.getString("game_bar_format", "full") ?: "full")
        updateUpdateInterval(prefs.getString("game_bar_update_interval", "1000") ?: "1000")
        updatePosition(prefs.getString("game_bar_position", "top_left") ?: "top_left")

        val spacing = prefs.getInt("game_bar_item_spacing", 8)
        updateItemSpacing(spacing)

        mLongPressEnabled = prefs.getBoolean("game_bar_longpress_enable", false)
        val lpTimeoutStr = prefs.getString("game_bar_longpress_timeout", "1000") ?: "1000"
        try {
            setLongPressThresholdMs(lpTimeoutStr.toLong())
        } catch (_: NumberFormatException) {
        }
    }

    fun show() {
        if (mIsShowing) return

        applyPreferences()

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        mLayoutParams = lp

        if ("draggable" == mPosition) {
            mDraggable = true
            loadSavedPosition(lp)
            if (lp.x == 0 && lp.y == 0) {
                lp.gravity = Gravity.TOP or Gravity.START
                lp.x = 0
                lp.y = 100
            }
        } else {
            mDraggable = false
            applyPosition(lp, mPosition)
        }

        val root = LinearLayout(mContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        mOverlayView = root
        mRootLayout = root
        applySplitMode()
        applyBackgroundStyle()
        applyPadding()

        root.setOnTouchListener { _, event ->
            if (mGestureDetector?.onTouchEvent(event) == true) {
                return@setOnTouchListener true
            }
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    if (mDraggable) {
                        initialX = lp.x
                        initialY = lp.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                    }
                    if (mLongPressEnabled) {
                        mPressActive = true
                        mDownX = event.rawX
                        mDownY = event.rawY
                        mHandler.postDelayed(mLongPressRunnable, mLongPressThresholdMs)
                    }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (mLongPressEnabled && mPressActive) {
                        val dx = abs(event.rawX - mDownX)
                        val dy = abs(event.rawY - mDownY)
                        if (dx > TOUCH_SLOP || dy > TOUCH_SLOP) {
                            mPressActive = false
                            mHandler.removeCallbacks(mLongPressRunnable)
                        }
                    }
                    if (mDraggable) {
                        val deltaX = (event.rawX - initialTouchX).toInt()
                        val deltaY = (event.rawY - initialTouchY).toInt()
                        lp.x = initialX + deltaX
                        lp.y = initialY + deltaY
                        mWindowManager.updateViewLayout(root, lp)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (mLongPressEnabled && mPressActive) {
                        mPressActive = false
                        mHandler.removeCallbacks(mLongPressRunnable)
                    }
                    if (mDraggable) {
                        PreferenceManager.getDefaultSharedPreferences(mContext)
                            .edit()
                            .putInt(PREF_KEY_X, lp.x)
                            .putInt(PREF_KEY_Y, lp.y)
                            .apply()
                    }
                    true
                }
                else -> false
            }
        }

        mWindowManager.addView(root, lp)
        mIsShowing = true
        startUpdates()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GameBarFpsMeter.getInstance(mContext).start()
        }
    }

    fun hide() {
        if (!mIsShowing) return
        mHandler.removeCallbacksAndMessages(null)
        mOverlayView?.let {
            mWindowManager.removeView(it)
            mOverlayView = null
        }
        mIsShowing = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GameBarFpsMeter.getInstance(mContext).stop()
        }
    }

    private fun updateStats() {
        val rootLayout = mRootLayout
        if (!mIsShowing || rootLayout == null) return

        rootLayout.removeAllViews()

        val statViews = mutableListOf<View>()

        // 1) FPS
        val fpsVal = GameBarFpsMeter.getInstance(mContext).getFps()
        val fpsStr = if (fpsVal >= 0) String.format(Locale.getDefault(), "%.0f", fpsVal) else "N/A"
        if (mShowFps) {
            statViews.add(createStatLine("FPS", fpsStr))
        }

        // 2) Battery temp
        var batteryTempStr = "N/A"
        if (mShowBatteryTemp) {
            val tmp = readLine(BATTERY_TEMP_PATH)
            if (!tmp.isNullOrEmpty()) {
                try {
                    val raw = tmp.trim().toInt()
                    val c = raw / 10f
                    batteryTempStr = String.format(Locale.getDefault(), "%.1f", c)
                } catch (_: NumberFormatException) {
                }
            }
            statViews.add(createStatLine("Temp", "$batteryTempStr°C"))
        }

        // 3) CPU usage
        var cpuUsageStr = "N/A"
        if (mShowCpuUsage) {
            cpuUsageStr = GameBarCpuInfo.getCpuUsage()
            val display = if ("N/A" == cpuUsageStr) "N/A" else "$cpuUsageStr%"
            statViews.add(createStatLine("CPU", display))
        }

        // 4) CPU freq
        if (mShowCpuClock) {
            val freqs = GameBarCpuInfo.getCpuFrequencies()
            if (freqs.isNotEmpty()) {
                statViews.add(buildCpuFreqView(freqs))
            }
        }

        // 5) CPU temp
        var cpuTempStr = "N/A"
        if (mShowCpuTemp) {
            cpuTempStr = GameBarCpuInfo.getCpuTemp()
            statViews.add(createStatLine("CPU Temp", if ("N/A" == cpuTempStr) "N/A" else "$cpuTempStr°C"))
        }

        // 6) RAM usage
        if (mShowRam) {
            val ramStr = GameBarMemInfo.getRamUsage()
            statViews.add(createStatLine("RAM", if ("N/A" == ramStr) "N/A" else "$ramStr MB"))
        }

        // 6.1) RAM speed
        if (mShowRamSpeed) {
            val ramSpeedStr = GameBarMemInfo.getRamSpeed()
            statViews.add(createStatLine("RAM Freq", ramSpeedStr))
        }

        // 6.2) RAM temp
        if (mShowRamTemp) {
            val ramTempStr = GameBarMemInfo.getRamTemp()
            statViews.add(createStatLine("RAM Temp", ramTempStr))
        }

        // 7) GPU usage
        var gpuUsageStr = "N/A"
        if (mShowGpuUsage) {
            gpuUsageStr = GameBarGpuInfo.getGpuUsage()
            statViews.add(createStatLine("GPU", if ("N/A" == gpuUsageStr) "N/A" else "$gpuUsageStr%"))
        }

        // 8) GPU clock
        var gpuClockStr = "N/A"
        if (mShowGpuClock) {
            gpuClockStr = GameBarGpuInfo.getGpuClock()
            statViews.add(createStatLine("GPU Freq", if ("N/A" == gpuClockStr) "N/A" else "${gpuClockStr}MHz"))
        }

        // 9) GPU temp
        var gpuTempStr = "N/A"
        if (mShowGpuTemp) {
            gpuTempStr = GameBarGpuInfo.getGpuTemp()
            statViews.add(createStatLine("GPU Temp", if ("N/A" == gpuTempStr) "N/A" else "$gpuTempStr°C"))
        }

        if ("side_by_side" == mSplitMode) {
            rootLayout.orientation = LinearLayout.HORIZONTAL
            if ("minimal" == mOverlayFormat) {
                for (i in statViews.indices) {
                    rootLayout.addView(statViews[i])
                    if (i < statViews.size - 1) {
                        rootLayout.addView(createDotView())
                    }
                }
            } else {
                for (view in statViews) {
                    rootLayout.addView(view)
                }
            }
        } else {
            rootLayout.orientation = LinearLayout.VERTICAL
            for (view in statViews) {
                rootLayout.addView(view)
            }
        }

        if (GameDataExport.getInstance().isCapturing()) {
            val dateTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            val pkgName = ForegroundAppDetector.getForegroundPackageName(mContext)

            GameDataExport.getInstance().addOverlayData(
                dateTime,
                pkgName,
                fpsStr,
                batteryTempStr,
                cpuUsageStr,
                cpuTempStr,
                gpuUsageStr,
                gpuClockStr,
                gpuTempStr
            )
        }

        val overlay = mOverlayView
        val lp = mLayoutParams
        if (overlay != null && lp != null) {
            mWindowManager.updateViewLayout(overlay, lp)
        }
    }

    private fun buildCpuFreqView(freqs: List<String>): View {
        val freqContainer = LinearLayout(mContext).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val spacingPx = dpToPx(mContext, mItemSpacingDp)
        val outerLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(spacingPx, spacingPx / 2, spacingPx, spacingPx / 2)
        }
        freqContainer.layoutParams = outerLp

        if ("full" == mOverlayFormat) {
            val labelTv = TextView(mContext).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSizeSp.toFloat())
                setTextColor(parseColorSafe(mTitleColorHex))
                text = "CPU Freq "
            }
            freqContainer.addView(labelTv)
        }

        val verticalFreqs = LinearLayout(mContext).apply {
            orientation = LinearLayout.VERTICAL
        }

        for (freqLine in freqs) {
            val lineLayout = LinearLayout(mContext).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val freqTv = TextView(mContext).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSizeSp.toFloat())
                setTextColor(parseColorSafe(mValueColorHex))
                text = freqLine
            }

            lineLayout.addView(freqTv)
            lineLayout.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(spacingPx, spacingPx / 4, spacingPx, spacingPx / 4)
            }

            verticalFreqs.addView(lineLayout)
        }

        freqContainer.addView(verticalFreqs)
        return freqContainer
    }

    private fun createStatLine(title: String, rawValue: String): LinearLayout {
        val lineLayout = LinearLayout(mContext).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        if ("full" == mOverlayFormat) {
            val tvTitle = TextView(mContext).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSizeSp.toFloat())
                setTextColor(parseColorSafe(mTitleColorHex))
                text = if (title.isEmpty()) "" else "$title "
            }

            val tvValue = TextView(mContext).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSizeSp.toFloat())
                setTextColor(parseColorSafe(mValueColorHex))
                text = rawValue
            }

            lineLayout.addView(tvTitle)
            lineLayout.addView(tvValue)
        } else {
            val tvMinimal = TextView(mContext).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSizeSp.toFloat())
                setTextColor(parseColorSafe(mValueColorHex))
                text = rawValue
            }
            lineLayout.addView(tvMinimal)
        }

        val spacingPx = dpToPx(mContext, mItemSpacingDp)
        lineLayout.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(spacingPx, spacingPx / 2, spacingPx, spacingPx / 2)
        }

        return lineLayout
    }

    private fun createDotView(): View = TextView(mContext).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, mTextSizeSp.toFloat())
        setTextColor(parseColorSafe(mValueColorHex))
        text = " . "
    }

    private fun parseColorSafe(hex: String): Int = try {
        Color.parseColor(hex)
    } catch (_: Exception) {
        Color.WHITE
    }

    fun setShowBatteryTemp(show: Boolean) { mShowBatteryTemp = show }
    fun setShowCpuUsage(show: Boolean) { mShowCpuUsage = show }
    fun setShowCpuClock(show: Boolean) { mShowCpuClock = show }
    fun setShowCpuTemp(show: Boolean) { mShowCpuTemp = show }
    fun setShowRam(show: Boolean) { mShowRam = show }
    fun setShowFps(show: Boolean) { mShowFps = show }

    fun setShowGpuUsage(show: Boolean) { mShowGpuUsage = show }
    fun setShowGpuClock(show: Boolean) { mShowGpuClock = show }
    fun setShowGpuTemp(show: Boolean) { mShowGpuTemp = show }

    fun setShowRamSpeed(show: Boolean) { mShowRamSpeed = show }
    fun setShowRamTemp(show: Boolean) { mShowRamTemp = show }

    fun updateTextSize(sp: Int) {
        mTextSizeSp = sp
    }

    fun updateCornerRadius(radius: Int) {
        mCornerRadius = radius
        applyBackgroundStyle()
    }

    fun updateBackgroundAlpha(alpha: Int) {
        mBackgroundAlpha = alpha
        applyBackgroundStyle()
    }

    fun updatePadding(dp: Int) {
        mPaddingDp = dp
        applyPadding()
    }

    fun updateTitleColor(hex: String) {
        mTitleColorHex = hex
    }

    fun updateValueColor(hex: String) {
        mValueColorHex = hex
    }

    fun updateOverlayFormat(format: String) {
        mOverlayFormat = format
        if (mIsShowing) {
            updateStats()
        }
    }

    fun updateItemSpacing(dp: Int) {
        mItemSpacingDp = dp
        if (mIsShowing) {
            updateStats()
        }
    }

    private fun applyBackgroundStyle() {
        val color = Color.argb(mBackgroundAlpha, 0, 0, 0)
        mBgDrawable.setColor(color)
        mBgDrawable.cornerRadius = mCornerRadius.toFloat()

        mOverlayView?.background = mBgDrawable
    }

    private fun applyPadding() {
        mRootLayout?.let { root ->
            val px = dpToPx(mContext, mPaddingDp)
            root.setPadding(px, px, px, px)
        }
    }

    fun updatePosition(pos: String) {
        mPosition = pos
        val overlay = mOverlayView
        val lp = mLayoutParams
        if (mIsShowing && overlay != null && lp != null) {
            if ("draggable" == mPosition) {
                mDraggable = true
                loadSavedPosition(lp)
                if (lp.x == 0 && lp.y == 0) {
                    lp.gravity = Gravity.TOP or Gravity.START
                    lp.x = 0
                    lp.y = 100
                }
            } else {
                mDraggable = false
                applyPosition(lp, mPosition)
            }
            mWindowManager.updateViewLayout(overlay, lp)
        }
    }

    fun updateSplitMode(mode: String) {
        mSplitMode = mode
        if (mIsShowing && mOverlayView != null) {
            applySplitMode()
            updateStats()
        }
    }

    fun updateUpdateInterval(intervalStr: String) {
        mUpdateIntervalMs = try {
            intervalStr.toInt()
        } catch (_: NumberFormatException) {
            1000
        }
        if (mIsShowing) {
            startUpdates()
        }
    }

    fun setLongPressEnabled(enabled: Boolean) {
        mLongPressEnabled = enabled
    }

    fun setLongPressThresholdMs(ms: Long) {
        mLongPressThresholdMs = ms
    }

    fun setDoubleTapCaptureEnabled(enabled: Boolean) {
        mDoubleTapCaptureEnabled = enabled
    }

    fun setSingleTapToggleEnabled(enabled: Boolean) {
        mSingleTapToggleEnabled = enabled
    }

    private fun startUpdates() {
        mHandler.removeCallbacksAndMessages(null)
        mHandler.post(mUpdateRunnable)
    }

    private fun applySplitMode() {
        mRootLayout?.orientation = if ("side_by_side" == mSplitMode) {
            LinearLayout.HORIZONTAL
        } else {
            LinearLayout.VERTICAL
        }
    }

    private fun loadSavedPosition(lp: WindowManager.LayoutParams) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(mContext)
        val savedX = prefs.getInt(PREF_KEY_X, Int.MIN_VALUE)
        val savedY = prefs.getInt(PREF_KEY_Y, Int.MIN_VALUE)
        if (savedX != Int.MIN_VALUE && savedY != Int.MIN_VALUE) {
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = savedX
            lp.y = savedY
        }
    }

    private fun applyPosition(lp: WindowManager.LayoutParams, pos: String) {
        when (pos) {
            "top_left" -> {
                lp.gravity = Gravity.TOP or Gravity.START
                lp.x = 0
                lp.y = 100
            }
            "top_center" -> {
                lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                lp.y = 100
            }
            "top_right" -> {
                lp.gravity = Gravity.TOP or Gravity.END
                lp.x = 0
                lp.y = 100
            }
            "bottom_left" -> {
                lp.gravity = Gravity.BOTTOM or Gravity.START
                lp.x = 0
                lp.y = 100
            }
            "bottom_center" -> {
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.y = 100
            }
            "bottom_right" -> {
                lp.gravity = Gravity.BOTTOM or Gravity.END
                lp.x = 0
                lp.y = 100
            }
            else -> {
                lp.gravity = Gravity.TOP or Gravity.START
                lp.x = 0
                lp.y = 100
            }
        }
    }

    private fun readLine(path: String): String? = try {
        BufferedReader(FileReader(path)).use { it.readLine() }
    } catch (_: IOException) {
        null
    }

    private fun openOverlaySettings() {
        try {
            val intent = Intent(mContext, GameBarSettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            mContext.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    companion object {
        @Volatile
        private var sInstance: GameBar? = null

        fun getInstance(context: Context): GameBar =
            sInstance ?: synchronized(this) {
                sInstance ?: GameBar(context.applicationContext).also { sInstance = it }
            }

        private const val FPS_PATH = "/sys/class/drm/sde-crtc-0/measured_fps"
        private const val BATTERY_TEMP_PATH = "/sys/class/power_supply/battery/temp"

        private const val PREF_KEY_X = "game_bar_x"
        private const val PREF_KEY_Y = "game_bar_y"
        private const val TOUCH_SLOP = 20f

        private fun dpToPx(context: Context, dp: Int): Int {
            val scale = context.resources.displayMetrics.density
            return (dp * scale).roundToInt()
        }
    }
}
