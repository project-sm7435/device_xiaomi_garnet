package org.lineageos.settings.resolution;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.LayoutPreference;
import com.android.settingslib.widget.SelectorWithWidgetPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

import java.util.ArrayList;
import java.util.List;

public class AppResolutionFragment extends SettingsBasePreferenceFragment {

    public static final String EXTRA_PACKAGE_NAME = "package_name";
    public static final String EXTRA_APP_LABEL = "app_label";

    private String mPackageName;
    private final List<SelectorWithWidgetPreference> mScalePrefs = new ArrayList<>();

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = requireContext();
        Intent intent = requireActivity().getIntent();
        mPackageName = intent.getStringExtra(EXTRA_PACKAGE_NAME);
        String appLabel = intent.getStringExtra(EXTRA_APP_LABEL);
        if (appLabel != null && !appLabel.isEmpty()) {
            requireActivity().setTitle(appLabel);
        }

        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        setPreferenceScreen(screen);

        LayoutPreference header = new LayoutPreference(context, R.layout.thermal_app_header);
        header.setKey("resolution_app_header");
        header.setSelectable(false);
        ImageView iconView = header.findViewById(R.id.app_icon);
        TextView nameView = header.findViewById(R.id.app_name);
        if (nameView != null && appLabel != null) {
            nameView.setText(appLabel);
        }
        if (iconView != null && mPackageName != null) {
            try {
                Drawable icon = context.getPackageManager().getApplicationIcon(mPackageName);
                iconView.setImageDrawable(icon);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        screen.addPreference(header);

        String currentScale = mPackageName != null
                ? SmartResolutionUtils.getAppScale(context, mPackageName)
                : SmartResolutionUtils.SCALE_NATIVE;

        mScalePrefs.clear();
        for (final String scale : SmartResolutionUtils.ALL_SCALES) {
            SelectorWithWidgetPreference pref = new SelectorWithWidgetPreference(context);
            pref.setKey("resolution_scale_" + scale);
            pref.setTitle(SmartResolutionUtils.getScaleTitleRes(scale));
            pref.setSummary(SmartResolutionUtils.getScaleDescRes(scale));
            pref.setChecked(scale.equals(currentScale));
            pref.setOnClickListener(p -> {
                if (mPackageName != null) {
                    SmartResolutionUtils.setAppScale(context, mPackageName, scale);
                }
                for (SelectorWithWidgetPreference item : mScalePrefs) {
                    item.setChecked(item == p);
                }
            });
            mScalePrefs.add(pref);
            screen.addPreference(pref);
        }
    }
}
