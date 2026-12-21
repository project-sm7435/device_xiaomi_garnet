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
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.window.TaskFpsCallback
import androidx.preference.PreferenceManager
import java.io.BufferedReader
import java.io.FileReader
import java.io.IOException

class GameBarFpsMeter private constructor(private val mContext: Context) {

    private val mWindowManager: WindowManager =
        mContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mPrefs: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(mContext)
    private var mCurrentFps = 0f
    private var mTaskFpsCallback: TaskFpsCallback? = null
    private var mCallbackRegistered = false
    private var mCurrentTaskId = -1
    private var mLastFpsUpdateTime = System.currentTimeMillis()
    private val mHandler = Handler(Looper.getMainLooper())

    private val mTaskCheckRunnable = object : Runnable {
        override fun run() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val newTaskId = getFocusedTaskId()
                if (newTaskId > 0 && newTaskId != mCurrentTaskId) {
                    reinitCallback()
                } else {
                    val now = System.currentTimeMillis()
                    if (now - mLastFpsUpdateTime > STALENESS_THRESHOLD_MS) {
                        reinitCallback()
                    }
                }
                mHandler.postDelayed(this, TASK_CHECK_INTERVAL_MS)
            }
        }
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            mTaskFpsCallback = object : TaskFpsCallback() {
                override fun onFpsReported(fps: Float) {
                    if (fps > 0) {
                        mCurrentFps = fps
                        mLastFpsUpdateTime = System.currentTimeMillis()
                    }
                }
            }
        }
    }

    fun start() {
        val method = mPrefs.getString("game_bar_fps_method", "new")
        if ("new" != method) return

        stop()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val taskId = getFocusedTaskId()
            if (taskId <= 0) return
            mCurrentTaskId = taskId
            try {
                mTaskFpsCallback?.let { cb ->
                    mWindowManager.registerTaskFpsCallback(mCurrentTaskId, { it.run() }, cb)
                    mCallbackRegistered = true
                }
            } catch (_: Exception) {
            }
            mLastFpsUpdateTime = System.currentTimeMillis()
            mHandler.postDelayed(mTaskCheckRunnable, TASK_CHECK_INTERVAL_MS)
        }
    }

    fun stop() {
        val method = mPrefs.getString("game_bar_fps_method", "new")
        if ("new" == method && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (mCallbackRegistered) {
                try {
                    mTaskFpsCallback?.let { mWindowManager.unregisterTaskFpsCallback(it) }
                } catch (_: Exception) {
                }
                mCallbackRegistered = false
            }
            mHandler.removeCallbacks(mTaskCheckRunnable)
        }
    }

    fun getFps(): Float {
        val method = mPrefs.getString("game_bar_fps_method", "new")
        return if ("legacy" == method) readLegacyFps() else mCurrentFps
    }

    private fun readLegacyFps(): Float {
        try {
            BufferedReader(FileReader("/sys/class/drm/sde-crtc-0/measured_fps")).use { br ->
                val line = br.readLine()
                if (line != null && line.startsWith("fps:")) {
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 2) {
                        return parts[1].trim().toFloat()
                    }
                }
            }
        } catch (_: IOException) {
        } catch (_: NumberFormatException) {
        }
        return -1f
    }

    private fun getFocusedTaskId(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return -1
        try {
            val atmClass = Class.forName("android.app.ActivityTaskManager")
            val getServiceMethod = atmClass.getDeclaredMethod("getService")
            val atmService = getServiceMethod.invoke(null) ?: return -1
            val getFocusedRootTaskInfoMethod = atmService.javaClass.getMethod("getFocusedRootTaskInfo")
            val taskInfo = getFocusedRootTaskInfoMethod.invoke(atmService)
            if (taskInfo != null) {
                return try {
                    taskInfo.javaClass.getField("taskId").getInt(taskInfo)
                } catch (_: NoSuchFieldException) {
                    try {
                        taskInfo.javaClass.getField("mTaskId").getInt(taskInfo)
                    } catch (_: NoSuchFieldException) {
                        -1
                    }
                }
            }
        } catch (_: Exception) {
        }
        return -1
    }

    private fun reinitCallback() {
        stop()
        mHandler.postDelayed({ start() }, 500L)
    }

    companion object {
        private const val TOLERANCE = 0.1f
        private const val STALENESS_THRESHOLD_MS = 2000L
        private const val TASK_CHECK_INTERVAL_MS = 1000L

        @Volatile
        private var sInstance: GameBarFpsMeter? = null

        fun getInstance(context: Context): GameBarFpsMeter =
            sInstance ?: synchronized(this) {
                sInstance ?: GameBarFpsMeter(context.applicationContext).also { sInstance = it }
            }
    }
}
