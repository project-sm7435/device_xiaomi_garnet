package org.lineageos.settings.resolution

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R
import java.text.Collator
import java.util.Locale

class PerAppResolutionFragment : SettingsBasePreferenceFragment() {

    private lateinit var mGamesCategory: PreferenceCategory
    private lateinit var mOthersCategory: PreferenceCategory
    private val mAllApps = mutableListOf<AppEntry>()
    private var mCurrentQuery = ""

    private data class AppEntry(
        val packageName: String,
        val label: String,
        val icon: Drawable,
        val isGame: Boolean
    )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = preferenceManager.context
        val screen = preferenceManager.createPreferenceScreen(context).apply {
            setTitle(R.string.smart_resolution_per_app_title)
        }
        preferenceScreen = screen

        val searchPref = LayoutPreference(context, R.layout.fragment_per_app_resolution).apply {
            key = "per_app_resolution_search"
            isSelectable = false
        }
        val searchBox = searchPref.findViewById<EditText>(R.id.resolution_search_apps)
        searchBox?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                mCurrentQuery = s?.toString() ?: ""
                rebuildList(mCurrentQuery)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        screen.addPreference(searchPref)

        mGamesCategory = PreferenceCategory(context).apply {
            key = "resolution_games_category"
            setTitle(R.string.smart_resolution_games_group)
        }
        screen.addPreference(mGamesCategory)

        mOthersCategory = PreferenceCategory(context).apply {
            key = "resolution_others_category"
            setTitle(R.string.smart_resolution_others_group)
        }
        screen.addPreference(mOthersCategory)

        loadInstalledApps(context)
        rebuildList(mCurrentQuery)
    }

    override fun onResume() {
        super.onResume()
        if (mAllApps.isNotEmpty()) {
            rebuildList(mCurrentQuery)
        }
    }

    private fun getCameraPackages(pm: PackageManager): Set<String> {
        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        val resolveInfos = pm.queryIntentActivities(cameraIntent, PackageManager.MATCH_ALL)
        val packages = resolveInfos.mapNotNull { it.activityInfo?.packageName }.toMutableSet()
        packages.addAll(
            listOf(
                "com.android.camera",
                "com.android.camera2",
                "org.lineageos.aperture",
                "com.google.android.GoogleCamera"
            )
        )
        return packages
    }

    private fun loadInstalledApps(context: Context) {
        mAllApps.clear()
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = pm.queryIntentActivities(mainIntent, 0)
        val uniqueApps = mutableMapOf<String, AppEntry>()
        val imm = context.getSystemService(InputMethodManager::class.java)
        val imePackages = imm?.inputMethodList?.map { it.packageName }?.toSet() ?: emptySet()
        val cameraPackages = getCameraPackages(pm)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName ||
                uniqueApps.containsKey(pkg) ||
                imePackages.contains(pkg) ||
                cameraPackages.contains(pkg)
            ) {
                continue
            }
            try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                val isGame = SmartResolutionUtils.isGame(context, appInfo, pkg)
                val label = info.loadLabel(pm)?.toString() ?: pkg
                val icon = info.loadIcon(pm)
                uniqueApps[pkg] = AppEntry(pkg, label, icon, isGame)
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }

        mAllApps.addAll(uniqueApps.values)
        val collator = Collator.getInstance(Locale.getDefault())
        mAllApps.sortWith { a, b -> collator.compare(a.label, b.label) }
    }

    private fun rebuildList(query: String) {
        val context = preferenceManager.context
        mGamesCategory.removeAll()
        mOthersCategory.removeAll()
        val q = query.trim().lowercase(Locale.getDefault())

        for (entry in mAllApps) {
            if (q.isNotEmpty() &&
                !entry.label.lowercase(Locale.getDefault()).contains(q) &&
                !entry.packageName.lowercase(Locale.getDefault()).contains(q)
            ) {
                continue
            }

            val currentScale = SmartResolutionUtils.getAppScale(context, entry.packageName)
            val pref = Preference(context).apply {
                key = "resolution_pref_${entry.packageName}"
                title = entry.label
                icon = entry.icon
                isPersistent = false
                setSummary(SmartResolutionUtils.getScaleTitleRes(currentScale))
                setOnPreferenceClickListener {
                    val intent = Intent(context, AppResolutionActivity::class.java).apply {
                        putExtra(AppResolutionFragment.EXTRA_PACKAGE_NAME, entry.packageName)
                        putExtra(AppResolutionFragment.EXTRA_APP_LABEL, entry.label)
                    }
                    startActivity(intent)
                    true
                }
            }

            if (entry.isGame) {
                mGamesCategory.addPreference(pref)
            } else {
                mOthersCategory.addPreference(pref)
            }
        }

        mGamesCategory.isVisible = mGamesCategory.preferenceCount > 0
        mOthersCategory.isVisible = mOthersCategory.preferenceCount > 0
    }
}
