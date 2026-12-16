package org.lineageos.settings.thermal;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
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

public class PerAppThermalFragment extends SettingsBasePreferenceFragment {

    private PreferenceCategory mAppsCategory;
    private final List<AppEntry> mAllApps = new ArrayList<>();
    private String[] mProfileValues;
    private CharSequence[] mDialogEntries;

    private static class AppEntry {
        final String packageName;
        final String label;
        final Drawable icon;

        AppEntry(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getPreferenceManager().getContext();
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        screen.setTitle(R.string.game_thermal_per_app_title);

        LayoutPreference searchPref = new LayoutPreference(context, R.layout.fragment_per_app_thermal);
        searchPref.setKey("per_app_thermal_search");
        searchPref.setSelectable(false);
        EditText searchBox = searchPref.findViewById(R.id.thermal_search_apps);
        if (searchBox != null) {
            searchBox.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    rebuildList(s != null ? s.toString() : "");
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        screen.addPreference(searchPref);

        mAppsCategory = new PreferenceCategory(context);
        mAppsCategory.setKey("per_app_thermal_list");
        screen.addPreference(mAppsCategory);
        setPreferenceScreen(screen);

        buildDialogEntries(context);
        loadInstalledApps(context);
        rebuildList("");
    }

    private void buildDialogEntries(Context context) {
        mProfileValues = context.getResources().getStringArray(
                R.array.game_thermal_app_profile_values);
        mDialogEntries = new CharSequence[mProfileValues.length];

        int secondaryColor;
        TypedArray ta = context.obtainStyledAttributes(
                new int[]{android.R.attr.textColorSecondary});
        try {
            secondaryColor = ta.getColor(0, 0xFF888888);
        } finally {
            ta.recycle();
        }

        for (int i = 0; i < mProfileValues.length; i++) {
            String value = mProfileValues[i];
            String title = context.getString(GameThermalUtils.getProfileNameRes(value));
            String desc = context.getString(GameThermalUtils.getProfileDescRes(value));

            SpannableStringBuilder sb = new SpannableStringBuilder(title);
            sb.append('\n');
            int start = sb.length();
            sb.append(desc);
            sb.setSpan(new RelativeSizeSpan(0.82f), start, sb.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(secondaryColor), start, sb.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            mDialogEntries[i] = sb;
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
                GameThermalUtils.detectDefaultProfile(context, appInfo, pkg);
                CharSequence labelSeq = info.loadLabel(pm);
                String label = labelSeq != null ? labelSeq.toString() : pkg;
                Drawable icon = info.loadIcon(pm);
                uniqueApps.put(pkg, new AppEntry(pkg, label, icon));
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }

        mAllApps.addAll(uniqueApps.values());
        Collator collator = Collator.getInstance(Locale.getDefault());
        Collections.sort(mAllApps, (a, b) -> {
            int pa = GameThermalUtils.getProfileRank(GameThermalUtils.getAppProfile(context, a.packageName));
            int pb = GameThermalUtils.getProfileRank(GameThermalUtils.getAppProfile(context, b.packageName));
            return pa != pb ? Integer.compare(pa, pb) : collator.compare(a.label, b.label);
        });
    }

    private void rebuildList(String query) {
        Context context = getPreferenceManager().getContext();
        mAppsCategory.removeAll();
        String q = query.trim().toLowerCase(Locale.getDefault());

        for (AppEntry entry : mAllApps) {
            if (!q.isEmpty()
                    && !entry.label.toLowerCase(Locale.getDefault()).contains(q)
                    && !entry.packageName.toLowerCase(Locale.getDefault()).contains(q)) {
                continue;
            }

            String current = GameThermalUtils.getAppProfile(context, entry.packageName);
            Preference pref = new Preference(context);
            pref.setKey("thermal_pref_" + entry.packageName);
            pref.setTitle(entry.label);
            pref.setIcon(entry.icon);
            pref.setPersistent(false);
            pref.setSummary(GameThermalUtils.getProfileNameRes(current));

            pref.setOnPreferenceClickListener(p -> {
                Intent intent = new Intent(context, AppThermalProfileActivity.class);
                intent.putExtra(AppThermalProfileFragment.EXTRA_PACKAGE_NAME, entry.packageName);
                intent.putExtra(AppThermalProfileFragment.EXTRA_APP_LABEL, entry.label);
                startActivity(intent);
                return true;
            });

            mAppsCategory.addPreference(pref);
        }
    }
}
