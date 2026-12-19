package org.lineageos.settings.thermal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.widget.EditText
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R
import java.text.Collator
import java.util.Locale

class PerAppThermalFragment : SettingsBasePreferenceFragment() {

    private lateinit var mAppsCategory: PreferenceCategory
    private val mAllApps = mutableListOf<AppEntry>()
    private lateinit var mProfileValues: Array<String>
    private lateinit var mDialogEntries: Array<CharSequence>

    private data class AppEntry(
        val packageName: String,
        val label: String,
        val icon: Drawable
    )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = preferenceManager.context
        val screen = preferenceManager.createPreferenceScreen(context).apply {
            setTitle(R.string.game_thermal_per_app_title)
        }

        val searchPref = LayoutPreference(context, R.layout.fragment_per_app_thermal).apply {
            key = "per_app_thermal_search"
            isSelectable = false
        }
        val searchBox = searchPref.findViewById<EditText>(R.id.thermal_search_apps)
        searchBox?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                rebuildList(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        screen.addPreference(searchPref)

        mAppsCategory = PreferenceCategory(context).apply {
            key = "per_app_thermal_list"
        }
        screen.addPreference(mAppsCategory)
        preferenceScreen = screen

        buildDialogEntries(context)
        loadInstalledApps(context)
        rebuildList("")
    }

    private fun buildDialogEntries(context: Context) {
        mProfileValues = context.resources.getStringArray(R.array.game_thermal_app_profile_values)

        val ta = context.obtainStyledAttributes(intArrayOf(android.R.attr.textColorSecondary))
        val secondaryColor = try {
            ta.getColor(0, 0xFF888888.toInt())
        } finally {
            ta.recycle()
        }

        mDialogEntries = Array(mProfileValues.size) { i ->
            val value = mProfileValues[i]
            val title = context.getString(GameThermalUtils.getProfileNameRes(value))
            val desc = context.getString(GameThermalUtils.getProfileDescRes(value))

            SpannableStringBuilder(title).apply {
                append('\n')
                val start = length
                append(desc)
                setSpan(RelativeSizeSpan(0.82f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(secondaryColor), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    private fun loadInstalledApps(context: Context) {
        mAllApps.clear()
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = pm.queryIntentActivities(mainIntent, 0)
        val uniqueApps = mutableMapOf<String, AppEntry>()

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || uniqueApps.containsKey(pkg)) continue
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                GameThermalUtils.detectDefaultProfile(context, appInfo, pkg)
                val label = info.loadLabel(pm)?.toString() ?: pkg
                val icon = info.loadIcon(pm)
                uniqueApps[pkg] = AppEntry(pkg, label, icon)
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }

        mAllApps.addAll(uniqueApps.values)
        val collator = Collator.getInstance(Locale.getDefault())
        mAllApps.sortWith { a, b ->
            val pa = GameThermalUtils.getProfileRank(GameThermalUtils.getAppProfile(context, a.packageName))
            val pb = GameThermalUtils.getProfileRank(GameThermalUtils.getAppProfile(context, b.packageName))
            if (pa != pb) pa.compareTo(pb) else collator.compare(a.label, b.label)
        }
    }

    private fun rebuildList(query: String) {
        val context = preferenceManager.context
        mAppsCategory.removeAll()
        val q = query.trim().lowercase(Locale.getDefault())

        for (entry in mAllApps) {
            if (q.isNotEmpty() &&
                !entry.label.lowercase(Locale.getDefault()).contains(q) &&
                !entry.packageName.lowercase(Locale.getDefault()).contains(q)
            ) {
                continue
            }

            val current = GameThermalUtils.getAppProfile(context, entry.packageName)
            val pref = Preference(context).apply {
                key = "thermal_pref_${entry.packageName}"
                title = entry.label
                icon = entry.icon
                isPersistent = false
                setSummary(GameThermalUtils.getProfileNameRes(current))
                setOnPreferenceClickListener {
                    val intent = Intent(context, AppThermalProfileActivity::class.java).apply {
                        putExtra(AppThermalProfileFragment.EXTRA_PACKAGE_NAME, entry.packageName)
                        putExtra(AppThermalProfileFragment.EXTRA_APP_LABEL, entry.label)
                    }
                    startActivity(intent)
                    true
                }
            }

            mAppsCategory.addPreference(pref)
        }
    }
}
