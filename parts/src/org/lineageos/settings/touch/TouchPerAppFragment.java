package org.lineageos.settings.touch;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceManager;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class TouchPerAppFragment extends SettingsBasePreferenceFragment {

    private EditText mSearchBar;
    private PreferenceCategory mCategory;
    private List<ApplicationInfo> mUserApps = new ArrayList<>();
    private PackageManager mPm;
    private SharedPreferences mPrefs;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = super.onCreateView(inflater, container, savedInstanceState);
        Context context = requireContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);

        mSearchBar = new EditText(context);
        mSearchBar.setId(View.generateViewId());
        mSearchBar.setHint(R.string.touch_search_apps_hint);
        mSearchBar.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        mSearchBar.setBackgroundResource(R.drawable.bg_search_rounded);
        int pad = (int) (context.getResources().getDisplayMetrics().density * 12);
        mSearchBar.setPadding(pad, pad, pad, pad);
        mSearchBar.setTextColor(context.getColor(R.color.app_name_text_selector));
        mSearchBar.setHintTextColor(context.getColor(R.color.app_package_text_selector));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int margin = (int) (context.getResources().getDisplayMetrics().density * 16);
        params.setMargins(margin, pad, margin, pad / 2);
        layout.addView(mSearchBar, params);

        if (root != null) {
            layout.addView(root);
        }

        mSearchBar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                populateAppList(s.toString().toLowerCase().trim());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        return layout;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = requireContext();
        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(context));
        mCategory = new PreferenceCategory(context);
        mCategory.setTitle(R.string.touch_per_app_title);
        getPreferenceScreen().addPreference(mCategory);

        mPm = context.getPackageManager();
        mPrefs = PreferenceManager.getDefaultSharedPreferences(context);

        List<ApplicationInfo> installed = mPm.getInstalledApplications(PackageManager.GET_META_DATA);
        mUserApps.clear();
        for (ApplicationInfo app : installed) {
            if (mPm.getLaunchIntentForPackage(app.packageName) == null) continue;
            if (app.packageName.equals(context.getPackageName())) continue;
            mUserApps.add(app);
        }
        Collections.sort(mUserApps, Comparator.comparing(a -> a.loadLabel(mPm).toString().toLowerCase()));
        populateAppList("");
    }

    private void populateAppList(String filter) {
        mCategory.removeAll();
        Context context = requireContext();
        Set<String> selected = mPrefs.getStringSet(TouchUtils.KEY_BOOST_APPS, new HashSet<>());

        for (ApplicationInfo app : mUserApps) {
            String label = app.loadLabel(mPm).toString();
            String pkg = app.packageName;
            if (!filter.isEmpty()
                    && !label.toLowerCase().contains(filter)
                    && !pkg.toLowerCase().contains(filter)) {
                continue;
            }
            boolean isGame = app.category == ApplicationInfo.CATEGORY_GAME
                    || (app.flags & ApplicationInfo.FLAG_IS_GAME) != 0;

            SwitchPreferenceCompat pref = new SwitchPreferenceCompat(context);
            pref.setTitle(label);
            pref.setSummary(isGame ? pkg + " • Game (auto)" : pkg);
            pref.setKey("touch_boost_" + pkg);
            pref.setChecked(isGame || selected.contains(pkg));
            pref.setIcon(app.loadIcon(mPm));
            pref.setOnPreferenceChangeListener((p, newValue) -> {
                Set<String> updated = new HashSet<>(
                        mPrefs.getStringSet(TouchUtils.KEY_BOOST_APPS, new HashSet<>()));
                if ((Boolean) newValue) {
                    updated.add(pkg);
                } else {
                    updated.remove(pkg);
                }
                mPrefs.edit().putStringSet(TouchUtils.KEY_BOOST_APPS, updated).apply();
                return true;
            });
            mCategory.addPreference(pref);
        }
    }
}
