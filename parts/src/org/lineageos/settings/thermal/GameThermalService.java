package org.lineageos.settings.thermal;

import android.app.ActivityTaskManager;
import android.app.IActivityTaskManager;
import android.app.Service;
import android.app.TaskStackListener;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GameThermalService extends Service {

    private static final String TAG = "GameThermalService";
    private static final String SYSTEMUI_PACKAGE = "com.android.systemui";

    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private IActivityTaskManager mActivityTaskManager;
    private volatile String mCurrentApp = "";
    private volatile boolean mScreenOn = true;

    private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                mScreenOn = false;
                scheduleApply(false);
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                mScreenOn = true;
                scheduleEvaluate(true);
            }
        }
    };

    private final BroadcastReceiver mPackageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Uri data = intent.getData();
            if (data == null) {
                return;
            }
            final String pkg = data.getEncodedSchemeSpecificPart();
            final String action = intent.getAction();
            final boolean replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false);

            if (mExecutor.isShutdown()) {
                return;
            }
            mExecutor.execute(() -> {
                if (Intent.ACTION_PACKAGE_ADDED.equals(action)) {
                    GameThermalUtils.invalidateCache(pkg);
                } else if (Intent.ACTION_PACKAGE_REMOVED.equals(action) && !replacing) {
                    GameThermalUtils.onPackageRemoved(context, pkg);
                }
            });
        }
    };

    private final TaskStackListener mTaskListener = new TaskStackListener() {
        @Override
        public void onTaskStackChanged() {
            if (mScreenOn) {
                scheduleEvaluate(false);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        mActivityTaskManager = ActivityTaskManager.getService();
        try {
            if (mActivityTaskManager != null) {
                mActivityTaskManager.registerTaskStackListener(mTaskListener);
            }
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to register TaskStackListener", e);
        }

        IntentFilter screenFilter = new IntentFilter();
        screenFilter.addAction(Intent.ACTION_SCREEN_OFF);
        screenFilter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(mScreenReceiver, screenFilter, Context.RECEIVER_NOT_EXPORTED);

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addDataScheme("package");
        registerReceiver(mPackageReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED);

        scheduleEvaluate(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        scheduleEvaluate(true);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(mScreenReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        try {
            unregisterReceiver(mPackageReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        try {
            if (mActivityTaskManager != null) {
                mActivityTaskManager.unregisterTaskStackListener(mTaskListener);
            }
        } catch (RemoteException ignored) {
        }
        mExecutor.shutdownNow();
        GameThermalUtils.setThermalProfile(GameThermalUtils.PROFILE_DEFAULT);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void scheduleApply(boolean screenOn) {
        if (mExecutor.isShutdown()) {
            return;
        }
        mExecutor.execute(() ->
                GameThermalUtils.applyForPackage(this, mCurrentApp, screenOn));
    }

    private void scheduleEvaluate(boolean force) {
        if (mExecutor.isShutdown()) {
            return;
        }
        mExecutor.execute(() -> evaluateForegroundApp(force));
    }

    private void evaluateForegroundApp(boolean force) {
        String pkg = mCurrentApp;
        try {
            if (mActivityTaskManager != null) {
                ActivityTaskManager.RootTaskInfo focusedTask =
                        mActivityTaskManager.getFocusedRootTaskInfo();
                if (focusedTask != null && focusedTask.topActivity != null) {
                    ComponentName taskComponent = focusedTask.topActivity;
                    String foregroundApp = taskComponent.getPackageName();
                    if (SYSTEMUI_PACKAGE.equals(foregroundApp)) {
                        if (force) {
                            GameThermalUtils.applyForPackage(this, mCurrentApp, mScreenOn);
                        }
                        return;
                    }
                    pkg = foregroundApp;
                }
            }
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to read focused root task", e);
        }
        if (!force && pkg.equals(mCurrentApp)) {
            return;
        }
        mCurrentApp = pkg;
        GameThermalUtils.applyForPackage(this, mCurrentApp, mScreenOn);
    }
}
