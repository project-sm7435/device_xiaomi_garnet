package org.lineageos.settings.charging;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.SystemProperties;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.CompoundButton;

import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.LayoutPreference;
import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class ChargingSettingsFragment extends SettingsBasePreferenceFragment
        implements CompoundButton.OnCheckedChangeListener,
        Preference.OnPreferenceChangeListener,
        TextureView.SurfaceTextureListener {

    private static final String KEY_BANNER = "charging_hero_banner";
    private static final String KEY_SMART = "charging_smart";
    private static final String KEY_EMERGENCY = "charging_emergency";
    private static final String KEY_HEAVY_LOAD = "charging_heavy_load";
    private static final String KEY_NIGHT = "charging_night";

    private static final String PROP_SMART = "persist.sys.garnet.charging.smart";
    private static final String PROP_EMERGENCY = "persist.sys.garnet.charging.emergency";
    private static final String PROP_HEAVY_LOAD = "persist.sys.garnet.charging.heavy_load";
    private static final String PROP_NIGHT = "persist.sys.garnet.charging.night";

    private MainSwitchPreference mSmartSwitch;
    private SwitchPreferenceCompat mEmergencySwitch;
    private SwitchPreferenceCompat mHeavyLoadSwitch;
    private SwitchPreferenceCompat mNightSwitch;

    private TextureView mHeroVideo;
    private MediaPlayer mMediaPlayer;
    private Surface mSurface;
    private boolean mIsCharging = false;
    private boolean mReceiverRegistered = false;

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            updateChargingVisual(plugged != 0);
        }
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.charging_settings, rootKey);

        LayoutPreference bannerPref = findPreference(KEY_BANNER);
        if (bannerPref != null) {
            mHeroVideo = bannerPref.findViewById(R.id.charging_hero_video);
            if (mHeroVideo != null) {
                mHeroVideo.setSurfaceTextureListener(this);
            }
        }

        boolean smartEnabled = SystemProperties.getBoolean(PROP_SMART, true);
        boolean emergencyEnabled = SystemProperties.getBoolean(PROP_EMERGENCY, true);
        boolean heavyLoadEnabled = SystemProperties.getBoolean(PROP_HEAVY_LOAD, true);
        boolean nightEnabled = SystemProperties.getBoolean(PROP_NIGHT, true);

        mSmartSwitch = findPreference(KEY_SMART);
        if (mSmartSwitch != null) {
            mSmartSwitch.setChecked(smartEnabled);
            mSmartSwitch.addOnSwitchChangeListener(this);
        }

        mEmergencySwitch = findPreference(KEY_EMERGENCY);
        if (mEmergencySwitch != null) {
            mEmergencySwitch.setChecked(emergencyEnabled);
            mEmergencySwitch.setEnabled(smartEnabled);
            mEmergencySwitch.setOnPreferenceChangeListener(this);
        }

        mHeavyLoadSwitch = findPreference(KEY_HEAVY_LOAD);
        if (mHeavyLoadSwitch != null) {
            mHeavyLoadSwitch.setChecked(heavyLoadEnabled);
            mHeavyLoadSwitch.setEnabled(smartEnabled);
            mHeavyLoadSwitch.setOnPreferenceChangeListener(this);
        }

        mNightSwitch = findPreference(KEY_NIGHT);
        if (mNightSwitch != null) {
            mNightSwitch.setChecked(nightEnabled);
            mNightSwitch.setEnabled(smartEnabled);
            mNightSwitch.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        Context ctx = getContext();
        if (ctx != null && !mReceiverRegistered) {
            Intent sticky = ctx.registerReceiver(
                    mBatteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            mReceiverRegistered = true;
            if (sticky != null) {
                int plugged = sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                updateChargingVisual(plugged != 0);
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        Context ctx = getContext();
        if (ctx != null && mReceiverRegistered) {
            ctx.unregisterReceiver(mBatteryReceiver);
            mReceiverRegistered = false;
        }
        stopVideo();
    }

    private void updateChargingVisual(boolean charging) {
        mIsCharging = charging;
        if (mHeroVideo == null) return;
        if (charging) {
            mHeroVideo.setVisibility(View.VISIBLE);
            if (mHeroVideo.isAvailable()) {
                startVideo(mHeroVideo.getSurfaceTexture());
            }
        } else {
            stopVideo();
            mHeroVideo.setVisibility(View.GONE);
        }
    }

    private void startVideo(SurfaceTexture st) {
        if (st == null || !mIsCharging || getContext() == null) return;
        if (mMediaPlayer != null) {
            if (!mMediaPlayer.isPlaying()) mMediaPlayer.start();
            return;
        }
        try {
            mSurface = new Surface(st);
            mMediaPlayer = new MediaPlayer();
            AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.charging_anim);
            if (afd == null) {
                stopVideo();
                return;
            }
            mMediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            mMediaPlayer.setSurface(mSurface);
            mMediaPlayer.setLooping(true);
            mMediaPlayer.setVolume(0f, 0f);
            mMediaPlayer.setOnPreparedListener(mp -> {
                if (mIsCharging) mp.start();
            });
            mMediaPlayer.prepareAsync();
        } catch (Exception e) {
            stopVideo();
        }
    }

    private void stopVideo() {
        if (mMediaPlayer != null) {
            try {
                if (mMediaPlayer.isPlaying()) mMediaPlayer.stop();
            } catch (Exception ignored) {
            }
            mMediaPlayer.release();
            mMediaPlayer = null;
        }
        if (mSurface != null) {
            mSurface.release();
            mSurface = null;
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        if (mIsCharging) startVideo(surface);
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        stopVideo();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture surface) {
    }

    @Override
    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
        SystemProperties.set(PROP_SMART, isChecked ? "1" : "0");
        if (mEmergencySwitch != null) mEmergencySwitch.setEnabled(isChecked);
        if (mHeavyLoadSwitch != null) mHeavyLoadSwitch.setEnabled(isChecked);
        if (mNightSwitch != null) mNightSwitch.setEnabled(isChecked);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        boolean enabled = (Boolean) newValue;
        String key = preference.getKey();
        if (KEY_EMERGENCY.equals(key)) {
            SystemProperties.set(PROP_EMERGENCY, enabled ? "1" : "0");
            return true;
        } else if (KEY_HEAVY_LOAD.equals(key)) {
            SystemProperties.set(PROP_HEAVY_LOAD, enabled ? "1" : "0");
            return true;
        } else if (KEY_NIGHT.equals(key)) {
            SystemProperties.set(PROP_NIGHT, enabled ? "1" : "0");
            return true;
        }
        return false;
    }
}
