package org.lineageos.settings.touch

import android.app.ActivityTaskManager
import android.app.IActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.RemoteException
import android.util.Log

class TouchMonitorService : Service() {

    private var mActivityTaskManager: IActivityTaskManager? = null
    private var mCurrentApp = ""
    private var mScreenOn = true
    private var mLastBoost: Boolean? = null

    private val mScreenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> mScreenOn = false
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
                    mCurrentApp = pkg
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

    private fun updateTouchBoost() {
        if (!mScreenOn) return
        val desired = TouchUtils.shouldBoostForPackage(this, mCurrentApp)
        if (mLastBoost == null || mLastBoost != desired) {
            TouchUtils.setGameMode(desired)
            mLastBoost = desired
        }
    }

    companion object {
        private const val TAG = "TouchMonitorService"
    }
}
