package org.lineageos.settings.touch

import org.lineageos.settings.resolution.SmartResolutionUtils

import android.app.ActivityTaskManager
import android.app.IActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.RemoteException
import android.util.Log

class TouchMonitorService : Service() {

    private var mActivityTaskManager: IActivityTaskManager? = null
    private var mCurrentApp = ""
    private var mScreenOn = true
    private var mLastBoost: Boolean? = null
    private var mLastSuperRes: Boolean? = null
    private var mLastEdgeMode: String? = null

    private var mGyroThread: HandlerThread? = null
    private var mGyroHandler: Handler? = null
    private var mGyroBoosted = false

    private val mGyroListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {}
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private val mScreenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    mScreenOn = false
                    resetGameFeatures()
                }
                Intent.ACTION_SCREEN_ON -> {
                    mScreenOn = true
                    updateTouchBoost()
                }
            }
        }
    }

    private val mTaskListener = object : TaskStackListener() {
        override fun onTaskStackChanged() {
            try {
                val focused = ActivityTaskManager.getService().focusedRootTaskInfo
                val pkg = focused?.topActivity?.packageName
                if (pkg != null && pkg != mCurrentApp) {
                    val prevApp = mCurrentApp
                    mCurrentApp = pkg
                    if (prevApp != null &&
                        SmartResolutionUtils.getAppScale(this@TouchMonitorService, prevApp) != SmartResolutionUtils.SCALE_NATIVE
                    ) {
                        SmartResolutionUtils.refreshDefaultIme(this@TouchMonitorService, pkg)
                    }
                    updateTouchBoost()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read foreground app", e)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            mActivityTaskManager = ActivityTaskManager.getService()
            mActivityTaskManager?.registerTaskStackListener(mTaskListener)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to register TaskStackListener", e)
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(mScreenReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        updateTouchBoost()
        return START_STICKY
    }

    override fun onDestroy() {
        resetGameFeatures()
        super.onDestroy()
        try {
            mActivityTaskManager?.unregisterTaskStackListener(mTaskListener)
        } catch (_: RemoteException) {
        }
        try {
            unregisterReceiver(mScreenReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun isGamePackage(pkg: String?): Boolean {
        if (pkg.isNullOrEmpty()) return false
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            ai.category == ApplicationInfo.CATEGORY_GAME ||
                (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    private fun setGyroBoost(enable: Boolean) {
        if (enable == mGyroBoosted) return
        val sm = getSystemService(SensorManager::class.java) ?: return
        if (enable) {
            val thread = mGyroThread?.takeIf { it.isAlive }
                ?: HandlerThread("GyroBoostThread").also {
                    it.start()
                    mGyroThread = it
                    mGyroHandler = Handler(it.looper)
                }
            val handler = mGyroHandler ?: Handler(thread.looper).also { mGyroHandler = it }
            val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val gameRv = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            var registered = false
            if (gyro != null) {
                registered = sm.registerListener(mGyroListener, gyro, 2500, 0, handler) || registered
            }
            if (gameRv != null) {
                registered = sm.registerListener(mGyroListener, gameRv, 5000, 0, handler) || registered
            }
            if (registered) {
                mGyroBoosted = true
            } else {
                thread.quitSafely()
                mGyroThread = null
                mGyroHandler = null
            }
        } else {
            sm.unregisterListener(mGyroListener)
            mGyroThread?.quitSafely()
            mGyroThread = null
            mGyroHandler = null
            mGyroBoosted = false
        }
    }

    private fun resetGameFeatures() {
        if (mLastBoost != false) {
            TouchUtils.setGameMode(false)
            mLastBoost = false
        }
        if (mLastSuperRes != false) {
            TouchUtils.setSuperResolution(false)
            mLastSuperRes = false
        }
        if (mLastEdgeMode != "0") {
            TouchUtils.setEdgeMode("0")
            mLastEdgeMode = "0"
        }
        setGyroBoost(false)
    }

    private fun updateTouchBoost() {
        if (!mScreenOn) return

        val inTargetApp = TouchUtils.isTargetGameOrApp(this, mCurrentApp)
        val desiredBoost = inTargetApp && TouchUtils.shouldBoostForPackage(this, mCurrentApp)
        val desiredSuperRes = inTargetApp && TouchUtils.isSuperResEnabled(this)
        val desiredEdge = if (inTargetApp) TouchUtils.getEdgeMode(this) else "0"

        if (mLastBoost == null || mLastBoost != desiredBoost) {
            TouchUtils.setGameMode(desiredBoost)
            mLastBoost = desiredBoost
        }
        if (mLastSuperRes == null || mLastSuperRes != desiredSuperRes) {
            TouchUtils.setSuperResolution(desiredSuperRes)
            mLastSuperRes = desiredSuperRes
        }
        if (mLastEdgeMode == null || mLastEdgeMode != desiredEdge) {
            TouchUtils.setEdgeMode(desiredEdge)
            mLastEdgeMode = desiredEdge
        }

        val masterOn = TouchUtils.isMasterGameModeEnabled(this)
        setGyroBoost(masterOn && isGamePackage(mCurrentApp))
    }

    companion object {
        private const val TAG = "TouchMonitorService"
    }
}
