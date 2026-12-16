package org.lineageos.settings.thermal;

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

public class AppThermalProfileFragment extends SettingsBasePreferenceFragment {

    public static final String EXTRA_PACKAGE_NAME = "package_name";
    public static final String EXTRA_APP_LABEL = "app_label";

    private String mPackageName;
    private final List<SelectorWithWidgetPreference> mProfilePrefs = new ArrayList<>();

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

        // App icon + name header
        LayoutPreference header = new LayoutPreference(context, R.layout.thermal_app_header);
        header.setKey("thermal_app_header");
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

        // 9 profile radio cards
String[] entries = getResources().getStringArray(R.array.game_thermal_app_profile_entries);
        String[] values = getResources().getStringArray(R.array.game_thermal_app_profile_values);
        String currentProfile = mPackageName != null
                ? GameThermalUtils.getAppProfile(context, mPackageName)
                : values[0];

        mProfilePrefs.clear();
        for (int i = 0; i < values.length && i < entries.length; i++) {
            final String value = values[i];
            SelectorWithWidgetPreference pref = new SelectorWithWidgetPreference(context);
            pref.setKey("profile_" + value);
            pref.setTitle(entries[i]);
            pref.setSummary(GameThermalUtils.getProfileDescRes(value));
            pref.setChecked(value.equals(currentProfile));
            pref.setOnClickListener(p -> {
                if (mPackageName != null) {
                    GameThermalUtils.setAppProfile(context, mPackageName, value);
                }
                for (SelectorWithWidgetPreference item : mProfilePrefs) {
                    item.setChecked(item == p);
                }
            });
            mProfilePrefs.add(pref);
            screen.addPreference(pref);
        }
    }
}
