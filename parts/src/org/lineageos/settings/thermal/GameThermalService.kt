package org.lineageos.settings.thermal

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
import java.util.concurrent.Executors

class GameThermalService : Service() {

    private val mExecutor = Executors.newSingleThreadExecutor()
    private var mActivityTaskManager: IActivityTaskManager? = null

    @Volatile
    private var mCurrentApp = ""

    @Volatile
    private var mScreenOn = true

    private val mScreenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    mScreenOn = false
                    scheduleApply(false)
                }
                Intent.ACTION_SCREEN_ON -> {
                    mScreenOn = true
                    scheduleEvaluate(true)
                }
            }
        }
    }

    private val mPackageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val data = intent.data ?: return
            val pkg = data.encodedSchemeSpecificPart
            val action = intent.action
            val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)

            if (mExecutor.isShutdown) return
            mExecutor.execute {
                if (Intent.ACTION_PACKAGE_ADDED == action) {
                    GameThermalUtils.invalidateCache(pkg)
                } else if (Intent.ACTION_PACKAGE_REMOVED == action && !replacing) {
                    GameThermalUtils.onPackageRemoved(context, pkg)
                }
            }
        }
    }

    private val mTaskListener = object : TaskStackListener() {
        override fun onTaskStackChanged() {
            if (mScreenOn) {
                scheduleEvaluate(false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        mActivityTaskManager = ActivityTaskManager.getService()
        try {
            mActivityTaskManager?.registerTaskStackListener(mTaskListener)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to register TaskStackListener", e)
        }

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(mScreenReceiver, screenFilter, Context.RECEIVER_NOT_EXPORTED)

        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        registerReceiver(mPackageReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)

        scheduleEvaluate(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scheduleEvaluate(true)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(mScreenReceiver)
        } catch (_: IllegalArgumentException) {
        }
        try {
            unregisterReceiver(mPackageReceiver)
        } catch (_: IllegalArgumentException) {
        }
        try {
            mActivityTaskManager?.unregisterTaskStackListener(mTaskListener)
        } catch (_: RemoteException) {
        }
        mExecutor.shutdownNow()
        GameThermalUtils.setThermalProfile(GameThermalUtils.PROFILE_DEFAULT)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun scheduleApply(screenOn: Boolean) {
        if (mExecutor.isShutdown) return
        mExecutor.execute {
            GameThermalUtils.applyForPackage(this, mCurrentApp, screenOn)
        }
    }

    private fun scheduleEvaluate(force: Boolean) {
        if (mExecutor.isShutdown) return
        mExecutor.execute { evaluateForegroundApp(force) }
    }

    private fun evaluateForegroundApp(force: Boolean) {
        var pkg = mCurrentApp
        try {
            val focusedTask = mActivityTaskManager?.focusedRootTaskInfo
            val topActivity = focusedTask?.topActivity
            if (topActivity != null) {
                val foregroundApp = topActivity.packageName
                if (SYSTEMUI_PACKAGE == foregroundApp) {
                    if (force) {
                        GameThermalUtils.applyForPackage(this, mCurrentApp, mScreenOn)
                    }
                    return
                }
                pkg = foregroundApp
            }
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to read focused root task", e)
        }
        if (!force && pkg == mCurrentApp) return
        mCurrentApp = pkg
        GameThermalUtils.applyForPackage(this, mCurrentApp, mScreenOn)
    }

    companion object {
        private const val TAG = "GameThermalService"
        private const val SYSTEMUI_PACKAGE = "com.android.systemui"
    }
}
