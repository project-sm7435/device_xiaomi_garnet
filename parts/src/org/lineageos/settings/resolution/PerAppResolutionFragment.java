package org.lineageos.settings.resolution;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.LayoutPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PerAppResolutionFragment extends SettingsBasePreferenceFragment {

    private PreferenceCategory mGamesCategory;
    private PreferenceCategory mOthersCategory;
    private final List<AppEntry> mAllApps = new ArrayList<>();
    private String mCurrentQuery = "";

    private static class AppEntry {
        final String packageName;
        final String label;
        final Drawable icon;
        final boolean isGame;

        AppEntry(String packageName, String label, Drawable icon, boolean isGame) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
            this.isGame = isGame;
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getPreferenceManager().getContext();
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        screen.setTitle(R.string.smart_resolution_per_app_title);
        setPreferenceScreen(screen);

        LayoutPreference searchPref = new LayoutPreference(context, R.layout.fragment_per_app_resolution);
        searchPref.setKey("per_app_resolution_search");
        searchPref.setSelectable(false);
        EditText searchBox = searchPref.findViewById(R.id.resolution_search_apps);
        if (searchBox != null) {
            searchBox.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    mCurrentQuery = s != null ? s.toString() : "";
                    rebuildList(mCurrentQuery);
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        screen.addPreference(searchPref);

        mGamesCategory = new PreferenceCategory(context);
        mGamesCategory.setKey("resolution_games_category");
        mGamesCategory.setTitle(R.string.smart_resolution_games_group);
        screen.addPreference(mGamesCategory);

        mOthersCategory = new PreferenceCategory(context);
        mOthersCategory.setKey("resolution_others_category");
        mOthersCategory.setTitle(R.string.smart_resolution_others_group);
        screen.addPreference(mOthersCategory);

        loadInstalledApps(context);
        rebuildList(mCurrentQuery);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!mAllApps.isEmpty()) {
            rebuildList(mCurrentQuery);
        }
    }

    private void loadInstalledApps(Context context) {
        mAllApps.clear();
        PackageManager pm = context.getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        Map<String, AppEntry> uniqueApps = new HashMap<>();

        for (ResolveInfo info : resolved) {
            if (info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (pkg == null || pkg.equals(context.getPackageName()) || uniqueApps.containsKey(pkg)) {
                continue;
            }
            try {
                ApplicationInfo appInfo = pm.getApplicationInfo(pkg, 0);
                boolean isGame = SmartResolutionUtils.isGame(context, appInfo, pkg);
                CharSequence labelSeq = info.loadLabel(pm);
                String label = labelSeq != null ? labelSeq.toString() : pkg;
                Drawable icon = info.loadIcon(pm);
                uniqueApps.put(pkg, new AppEntry(pkg, label, icon, isGame));
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }

        mAllApps.addAll(uniqueApps.values());
        Collator collator = Collator.getInstance(Locale.getDefault());
        Collections.sort(mAllApps, (a, b) -> collator.compare(a.label, b.label));
    }

    private void rebuildList(String query) {
        Context context = getPreferenceManager().getContext();
        mGamesCategory.removeAll();
        mOthersCategory.removeAll();
        String q = query.trim().toLowerCase(Locale.getDefault());

        for (AppEntry entry : mAllApps) {
            if (!q.isEmpty()
                    && !entry.label.toLowerCase(Locale.getDefault()).contains(q)
                    && !entry.packageName.toLowerCase(Locale.getDefault()).contains(q)) {
                continue;
            }

            String currentScale = SmartResolutionUtils.getAppScale(context, entry.packageName);
            Preference pref = new Preference(context);
            pref.setKey("resolution_pref_" + entry.packageName);
            pref.setTitle(entry.label);
            pref.setIcon(entry.icon);
            pref.setPersistent(false);
            pref.setSummary(SmartResolutionUtils.getScaleTitleRes(currentScale));

            pref.setOnPreferenceClickListener(p -> {
                Intent intent = new Intent(context, AppResolutionActivity.class);
                intent.putExtra(AppResolutionFragment.EXTRA_PACKAGE_NAME, entry.packageName);
                intent.putExtra(AppResolutionFragment.EXTRA_APP_LABEL, entry.label);
                startActivity(intent);
                return true;
            });

            if (entry.isGame) {
                mGamesCategory.addPreference(pref);
            } else {
                mOthersCategory.addPreference(pref);
            }
        }

        mGamesCategory.setVisible(mGamesCategory.getPreferenceCount() > 0);
        mOthersCategory.setVisible(mOthersCategory.getPreferenceCount() > 0);
    }
}
