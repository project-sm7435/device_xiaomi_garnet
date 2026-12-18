package org.lineageos.settings.resolution;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.LayoutPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

public class SmartResolutionFragment extends SettingsBasePreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getPreferenceManager().getContext();
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        screen.setTitle(R.string.smart_resolution_title);
        setPreferenceScreen(screen);

        LayoutPreference previewPref = new LayoutPreference(context, R.layout.resolution_hero_banner);
        previewPref.setKey("smart_resolution_preview");
        previewPref.setSelectable(false);
        screen.addPreference(previewPref);

        Preference perAppPref = new Preference(context);
        perAppPref.setKey("smart_resolution_per_app");
        perAppPref.setTitle(R.string.smart_resolution_per_app_title);
        perAppPref.setSummary(R.string.smart_resolution_per_app_summary);
        perAppPref.setOnPreferenceClickListener(p -> {
            startActivity(new Intent(context, PerAppResolutionActivity.class));
            return true;
        });
        screen.addPreference(perAppPref);

        FooterPreference footer = new FooterPreference(context);
        footer.setKey("smart_resolution_footer");
        footer.setTitle(R.string.smart_resolution_footer);
        screen.addPreference(footer);
    }
}
