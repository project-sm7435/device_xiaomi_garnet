/*
 * Copyright (C) 2025 kenway214
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.gamebar

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class GameBarPerAppConfigFragment : SettingsBasePreferenceFragment() {

    private lateinit var mSearchBar: EditText
    private lateinit var mCategory: PreferenceCategory
    private lateinit var mAllApps: List<ApplicationInfo>
    private lateinit var mPm: PackageManager
    private lateinit var mAutoApps: Set<String>

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val root = super.onCreateView(inflater, container, savedInstanceState)
        val context = requireContext()
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        mSearchBar = EditText(context).apply {
            id = View.generateViewId()
            hint = "Search apps..."
            inputType = InputType.TYPE_CLASS_TEXT
            setBackgroundResource(R.drawable.bg_search_rounded)
            setPadding(24, 24, 24, 24)
            setTextColor(context.getColor(R.color.app_name_text_selector))
            setHintTextColor(context.getColor(R.color.app_package_text_selector))
        }
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            val margin = (context.resources.displayMetrics.density * 16).toInt() // 16dp
            setMargins(margin, 0, margin, 0)
        }
        layout.addView(mSearchBar, params)
        layout.addView(root)
        mSearchBar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                populateAppList(s?.toString()?.lowercase() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        return layout
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        preferenceScreen = preferenceManager.createPreferenceScreen(context)
        mCategory = PreferenceCategory(context).apply {
            title = "Configure Per-App GameBar"
        }
        preferenceScreen.addPreference(mCategory)
        mPm = context.packageManager
        mAllApps = mPm.getInstalledApplications(PackageManager.GET_META_DATA)
        mAutoApps = PreferenceManager.getDefaultSharedPreferences(context)
            .getStringSet(PREF_AUTO_APPS, emptySet()) ?: emptySet()
        populateAppList("")
    }

    private fun populateAppList(filter: String) {
        val context = requireContext()
        mCategory.removeAll()
        for (app in mAllApps) {
            if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            if (app.packageName == context.packageName) continue
            val label = app.loadLabel(mPm).toString().lowercase()
            val pkg = app.packageName.lowercase()
            if (filter.isNotEmpty() && !(label.contains(filter) || pkg.contains(filter))) continue
            val pref = SwitchPreferenceCompat(context).apply {
                title = app.loadLabel(mPm)
                summary = app.packageName
                key = "gamebar_${app.packageName}"
                isChecked = mAutoApps.contains(app.packageName)
                icon = app.loadIcon(mPm)
                setOnPreferenceChangeListener { _, newValue ->
                    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
                    val updated = HashSet(prefs.getStringSet(PREF_AUTO_APPS, emptySet()) ?: emptySet())
                    if (newValue as Boolean) {
                        updated.add(app.packageName)
                    } else {
                        updated.remove(app.packageName)
                    }
                    prefs.edit().putStringSet(PREF_AUTO_APPS, updated).apply()
                    true
                }
            }
            mCategory.addPreference(pref)
        }
    }

    companion object {
        const val PREF_AUTO_APPS = "game_bar_auto_apps"
    }
}
