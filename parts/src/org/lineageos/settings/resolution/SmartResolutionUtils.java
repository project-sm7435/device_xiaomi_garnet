package org.lineageos.settings.resolution;

import android.app.ActivityManager;
import android.app.compat.PackageOverride;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.ArrayMap;
import android.util.Log;

import com.android.internal.compat.CompatibilityOverrideConfig;
import com.android.internal.compat.IPlatformCompat;

import org.lineageos.settings.R;
import org.lineageos.settings.thermal.GameThermalUtils;

import java.util.Map;

public final class SmartResolutionUtils {

    private static final String TAG = "SmartResolutionUtils";
    private static final String PREFS_NAME = "smart_resolution_prefs";
    private static final String KEY_PREFIX = "scale_";

    public static final String SCALE_NATIVE = "100";
    public static final String SCALE_90 = "90";
    public static final String SCALE_80 = "80";
    public static final String SCALE_70 = "70";
    public static final String SCALE_60 = "60";
    public static final String SCALE_50 = "50";

    public static final String[] ALL_SCALES = {
        SCALE_NATIVE, SCALE_90, SCALE_80, SCALE_70, SCALE_60, SCALE_50
    };

    // AOSP PlatformCompat downscale change IDs
    private static final long CHANGE_DOWNSCALED = 168419799L;
    private static final long CHANGE_DOWNSCALE_90 = 182811243L;
    private static final long CHANGE_DOWNSCALE_80 = 176926753L;
    private static final long CHANGE_DOWNSCALE_70 = 176926829L;
    private static final long CHANGE_DOWNSCALE_60 = 176926771L;
    private static final long CHANGE_DOWNSCALE_50 = 176926741L;

    private static final long[] ALL_SCALE_IDS = {
        CHANGE_DOWNSCALE_90,
        CHANGE_DOWNSCALE_80,
        CHANGE_DOWNSCALE_70,
        CHANGE_DOWNSCALE_60,
        CHANGE_DOWNSCALE_50
    };

    private SmartResolutionUtils() {}

    public static boolean isGame(Context context, ApplicationInfo info, String pkg) {
        if (info != null && (info.category == ApplicationInfo.CATEGORY_GAME
                || (info.flags & ApplicationInfo.FLAG_IS_GAME) != 0)) {
            return true;
        }
        String thermalDefault = GameThermalUtils.detectDefaultProfile(context, info, pkg);
        return GameThermalUtils.PROFILE_GAMING.equals(thermalDefault);
    }

    public static String getAppScale(Context context, String packageName) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_PREFIX + packageName, SCALE_NATIVE);
    }

    public static void setAppScale(Context context, String packageName, String scale) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (SCALE_NATIVE.equals(scale)) {
            prefs.edit().remove(KEY_PREFIX + packageName).apply();
        } else {
            prefs.edit().putString(KEY_PREFIX + packageName, scale).apply();
        }
        applyCompatScale(context, packageName, scale);
    }

    private static void applyCompatScale(Context context, String packageName, String scale) {
        IPlatformCompat compat = IPlatformCompat.Stub.asInterface(
                ServiceManager.getService(Context.PLATFORM_COMPAT_SERVICE));
        if (compat == null) {
            Log.e(TAG, "IPlatformCompat service unavailable");
            return;
        }

        long targetId = getChangeIdForScale(scale);
        PackageOverride enable = new PackageOverride.Builder().setEnabled(true).build();
        PackageOverride disable = new PackageOverride.Builder().setEnabled(false).build();

        Map<Long, PackageOverride> overrides = new ArrayMap<>();
        overrides.put(CHANGE_DOWNSCALED, targetId != 0L ? enable : disable);
        for (long id : ALL_SCALE_IDS) {
            overrides.put(id, id == targetId ? enable : disable);
        }

        try {
            compat.putOverridesOnReleaseBuilds(new CompatibilityOverrideConfig(overrides), packageName);
        } catch (RemoteException | SecurityException e) {
            Log.e(TAG, "Failed to apply resolution scale " + scale + " for " + packageName, e);
            return;
        }

        try {
            ActivityManager am = context.getSystemService(ActivityManager.class);
            if (am != null) {
                am.forceStopPackage(packageName);
            }
        } catch (SecurityException e) {
            Log.w(TAG, "Could not force-stop " + packageName, e);
        }
    }

    private static long getChangeIdForScale(String scale) {
        switch (scale) {
            case SCALE_90: return CHANGE_DOWNSCALE_90;
            case SCALE_80: return CHANGE_DOWNSCALE_80;
            case SCALE_70: return CHANGE_DOWNSCALE_70;
            case SCALE_60: return CHANGE_DOWNSCALE_60;
            case SCALE_50: return CHANGE_DOWNSCALE_50;
            default: return 0L;
        }
    }

    public static int getScaleTitleRes(String scale) {
        switch (scale) {
            case SCALE_90: return R.string.smart_resolution_scale_90_title;
            case SCALE_80: return R.string.smart_resolution_scale_80_title;
            case SCALE_70: return R.string.smart_resolution_scale_70_title;
            case SCALE_60: return R.string.smart_resolution_scale_60_title;
            case SCALE_50: return R.string.smart_resolution_scale_50_title;
            default: return R.string.smart_resolution_scale_100_title;
        }
    }

    public static int getScaleDescRes(String scale) {
        switch (scale) {
            case SCALE_90: return R.string.smart_resolution_scale_90_desc;
            case SCALE_80: return R.string.smart_resolution_scale_80_desc;
            case SCALE_70: return R.string.smart_resolution_scale_70_desc;
            case SCALE_60: return R.string.smart_resolution_scale_60_desc;
            case SCALE_50: return R.string.smart_resolution_scale_50_desc;
            default: return R.string.smart_resolution_scale_100_desc;
        }
    }
}
