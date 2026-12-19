package org.lineageos.settings.touch

import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class TouchPerAppFragment : SettingsBasePreferenceFragment() {

    private lateinit var mCategory: PreferenceCategory
    private val mUserApps = mutableListOf<ApplicationInfo>()
    private lateinit var mPm: PackageManager
    private lateinit var mPrefs: SharedPreferences

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)
        preferenceScreen = screen

        val searchPref = LayoutPreference(context, R.layout.touch_per_app_search).apply {
            key = "touch_per_app_search"
            order = 0
            isSelectable = false
        }
        screen.addPreference(searchPref)

        val searchBar = searchPref.findViewById<EditText>(R.id.touch_search_apps)
        searchBar?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                populateAppList(s?.toString()?.lowercase()?.trim() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        mCategory = PreferenceCategory(context).apply {
            order = 1
        }
        screen.addPreference(mCategory)

        mPm = context.packageManager
        mPrefs = PreferenceManager.getDefaultSharedPreferences(context)

        val installed = mPm.getInstalledApplications(PackageManager.GET_META_DATA)
        mUserApps.clear()
        for (app in installed) {
            if (mPm.getLaunchIntentForPackage(app.packageName) == null) continue
            if (app.packageName == context.packageName) continue
            mUserApps.add(app)
        }
        mUserApps.sortBy { it.loadLabel(mPm).toString().lowercase() }
        populateAppList("")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView?.apply {
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            post { listView?.scrollToPosition(0) }
        }
    }

    private fun populateAppList(filter: String) {
        mCategory.removeAll()
        val context = requireContext()
        val selected = mPrefs.getStringSet(TouchUtils.KEY_BOOST_APPS, emptySet()) ?: emptySet()

        for (app in mUserApps) {
            val label = app.loadLabel(mPm).toString()
            val pkg = app.packageName
            if (filter.isNotEmpty() &&
                !label.lowercase().contains(filter) &&
                !pkg.lowercase().contains(filter)
            ) {
                continue
            }
            val isGame = app.category == ApplicationInfo.CATEGORY_GAME ||
                (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0

            val pref = SwitchPreferenceCompat(context).apply {
                title = label
                summary = if (isGame) "$pkg • Game (auto)" else pkg
                key = "touch_boost_$pkg"
                isChecked = isGame || selected.contains(pkg)
                icon = app.loadIcon(mPm)
                setOnPreferenceChangeListener { _, newValue ->
                    val updated = HashSet(
                        mPrefs.getStringSet(TouchUtils.KEY_BOOST_APPS, emptySet()) ?: emptySet()
                    )
                    if (newValue as Boolean) {
                        updated.add(pkg)
                    } else {
                        updated.remove(pkg)
                    }
                    mPrefs.edit().putStringSet(TouchUtils.KEY_BOOST_APPS, updated).apply()
                    true
                }
            }
            mCategory.addPreference(pref)
        }
    }
}
