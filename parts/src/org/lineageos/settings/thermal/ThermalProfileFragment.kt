/*
 * Copyright (C) 2024 The LineageOS Project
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

package org.lineageos.settings.thermal

import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.SelectorWithWidgetPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class ThermalProfileFragment : SettingsBasePreferenceFragment() {

    private var mPackageName: String? = null
    private var mAppLabel: String? = null
    private lateinit var mThermalUtils: ThermalUtils
    private lateinit var mHeader: LayoutPreference
    private val mOptions = arrayOfNulls<SelectorWithWidgetPreference>(ThermalUtils.PROFILE_COUNT)
    private var mCurrentState = 0

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val args = arguments
        mPackageName = args?.getString(EXTRA_PACKAGE_NAME)
        mAppLabel = args?.getString(EXTRA_APP_LABEL)

        val ctx = requireContext()
        mThermalUtils = ThermalUtils(ctx)
        mCurrentState = mThermalUtils.getStateForPackage(mPackageName)

        val screen = preferenceManager.createPreferenceScreen(ctx)

        mHeader = LayoutPreference(ctx, R.layout.thermal_app_header).apply {
            isSelectable = false
        }
        screen.addPreference(mHeader)

        for (state in 0 until ThermalUtils.PROFILE_COUNT) {
            val pref = SelectorWithWidgetPreference(ctx).apply {
                setTitle(ThermalUtils.getProfileNameRes(state))
                setSummary(ThermalUtils.getProfileDescRes(state))
                isPersistent = false
                isChecked = state == mCurrentState
                setOnPreferenceClickListener {
                    selectProfile(state)
                    true
                }
            }
            screen.addPreference(pref)
            mOptions[state] = pref
        }

        val footer = FooterPreference(ctx).apply {
            setTitle(R.string.thermal_profile_footer)
            isSelectable = false
        }
        screen.addPreference(footer)

        preferenceScreen = screen
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val icon = mHeader.findViewById<ImageView>(R.id.thermal_app_icon)
        try {
            val pkg = mPackageName
            if (pkg != null) {
                icon.setImageDrawable(requireContext().packageManager.getApplicationIcon(pkg))
            } else {
                icon.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        } catch (e: PackageManager.NameNotFoundException) {
            icon.setImageResource(android.R.drawable.sym_def_app_icon)
        }
        val name = mHeader.findViewById<TextView>(R.id.thermal_app_name)
        name.text = mAppLabel
    }

    override fun onResume() {
        super.onResume()
        requireActivity().title = mAppLabel
    }

    private fun selectProfile(state: Int) {
        if (state != mCurrentState) {
            mCurrentState = state
            mThermalUtils.writePackage(mPackageName, state)
        }
        for (i in mOptions.indices) {
            mOptions[i]?.isChecked = i == mCurrentState
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_APP_LABEL = "app_label"
    }
}
