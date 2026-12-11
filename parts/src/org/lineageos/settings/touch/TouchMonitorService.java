package org.lineageos.settings.touch;

import android.app.ActivityTaskManager;
import android.app.IActivityTaskManager;
import android.app.Service;
import android.app.TaskStackListener;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

public class TouchMonitorService extends Service {
    private static final String TAG = "TouchMonitorService";

    private IActivityTaskManager mActivityTaskManager;
    private String mCurrentApp = "";
    private boolean mScreenOn = true;
    private Boolean mLastBoost = null;

    private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                mScreenOn = false;
            } else if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                mScreenOn = true;
                updateTouchBoost();
            }
        }
    };

    private final TaskStackListener mTaskListener = new TaskStackListener() {
        @Override
        public void onTaskStackChanged() {
            try {
                ActivityTaskManager.RootTaskInfo focused =
                        ActivityTaskManager.getService().getFocusedRootTaskInfo();
                if (focused != null && focused.topActivity != null) {
                    String pkg = focused.topActivity.getPackageName();
                    if (!pkg.equals(mCurrentApp)) {
                        mCurrentApp = pkg;
                        updateTouchBoost();
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to read foreground app", e);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            mActivityTaskManager = ActivityTaskManager.getService();
            mActivityTaskManager.registerTaskStackListener(mTaskListener);
        } catch (RemoteException e) {
            Log.e(TAG, "Failed to register TaskStackListener", e);
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(mScreenReceiver, filter);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        updateTouchBoost();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            if (mActivityTaskManager != null) {
                mActivityTaskManager.unregisterTaskStackListener(mTaskListener);
            }
        } catch (RemoteException ignored) {}
        try {
            unregisterReceiver(mScreenReceiver);
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void updateTouchBoost() {
        if (!mScreenOn) return;
        boolean desired = TouchUtils.shouldBoostForPackage(this, mCurrentApp);
        if (mLastBoost == null || mLastBoost != desired) {
            TouchUtils.setGameMode(desired);
            mLastBoost = desired;
        }
    }
}
