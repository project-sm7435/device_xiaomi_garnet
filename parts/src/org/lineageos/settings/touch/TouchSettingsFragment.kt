package org.lineageos.settings.touch

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.CompoundButton
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R

class TouchSettingsFragment :
    SettingsBasePreferenceFragment(),
    CompoundButton.OnCheckedChangeListener,
    Preference.OnPreferenceChangeListener {

    private lateinit var mPrefs: SharedPreferences

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.touch_settings, rootKey)
        mPrefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

        val gameSupported = TouchUtils.isGameModeSupported()

        findPreference<MainSwitchPreference>(TouchUtils.KEY_GAME_MODE)?.let { gameMode ->
            if (!gameSupported) {
                preferenceScreen.removePreference(gameMode)
            } else {
                gameMode.isChecked = mPrefs.getBoolean(TouchUtils.KEY_GAME_MODE, false)
                gameMode.addOnSwitchChangeListener(this)
            }
        }

        findPreference<SwitchPreferenceCompat>(TouchUtils.KEY_AUTO_BOOST)?.let { autoBoost ->
            if (!gameSupported) {
                preferenceScreen.removePreference(autoBoost)
            } else {
                autoBoost.isChecked = mPrefs.getBoolean(TouchUtils.KEY_AUTO_BOOST, true)
                autoBoost.onPreferenceChangeListener = this
            }
        }

        findPreference<Preference>(TouchUtils.KEY_PER_APP_BOOST)?.let { perApp ->
            if (!gameSupported) {
                preferenceScreen.removePreference(perApp)
            } else {
                perApp.setOnPreferenceClickListener {
                    startActivity(Intent(requireContext(), TouchPerAppActivity::class.java))
                    true
                }
            }
        }

        findPreference<SwitchPreferenceCompat>(TouchUtils.KEY_SUPER_RES)?.let { superRes ->
            if (!TouchUtils.isSuperResSupported()) {
                preferenceScreen.removePreference(superRes)
            } else {
                superRes.isChecked = mPrefs.getBoolean(TouchUtils.KEY_SUPER_RES, true)
                superRes.onPreferenceChangeListener = this
            }
        }

        findPreference<ListPreference>(TouchUtils.KEY_EDGE_MODE)?.let { edgeMode ->
            if (!TouchUtils.isEdgeModeSupported()) {
                preferenceScreen.removePreference(edgeMode)
            } else {
                edgeMode.value = mPrefs.getString(TouchUtils.KEY_EDGE_MODE, "0")
                edgeMode.onPreferenceChangeListener = this
            }
        }

        findPreference<SwitchPreferenceCompat>(TouchUtils.KEY_POCKET_MODE)?.let { pocketMode ->
            if (!TouchUtils.isPocketModeSupported()) {
                preferenceScreen.removePreference(pocketMode)
            } else {
                pocketMode.isChecked = mPrefs.getBoolean(TouchUtils.KEY_POCKET_MODE, false)
                pocketMode.onPreferenceChangeListener = this
            }
        }
    }

    override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
        mPrefs.edit().putBoolean(TouchUtils.KEY_GAME_MODE, isChecked).apply()
        if (!isChecked) {
            TouchUtils.setGameMode(false)
        }
        TouchUtils.startService(requireContext())
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        return when (preference.key) {
            TouchUtils.KEY_AUTO_BOOST -> {
                val enabled = newValue as Boolean
                mPrefs.edit().putBoolean(TouchUtils.KEY_AUTO_BOOST, enabled).apply()
                TouchUtils.startService(requireContext())
                true
            }
            TouchUtils.KEY_SUPER_RES -> {
                val enabled = newValue as Boolean
                mPrefs.edit().putBoolean(TouchUtils.KEY_SUPER_RES, enabled).apply()
                if (!enabled) {
                    TouchUtils.setSuperResolution(false)
                }
                TouchUtils.startService(requireContext())
                true
            }
            TouchUtils.KEY_EDGE_MODE -> {
                val mode = newValue as String
                mPrefs.edit().putString(TouchUtils.KEY_EDGE_MODE, mode).apply()
                if (mode == "0") {
                    TouchUtils.setEdgeMode("0")
                }
                TouchUtils.startService(requireContext())
                true
            }
            TouchUtils.KEY_POCKET_MODE -> {
                val enabled = newValue as Boolean
                mPrefs.edit().putBoolean(TouchUtils.KEY_POCKET_MODE, enabled).apply()
                TouchUtils.setPocketMode(enabled)
                true
            }
            else -> false
        }
    }
}
