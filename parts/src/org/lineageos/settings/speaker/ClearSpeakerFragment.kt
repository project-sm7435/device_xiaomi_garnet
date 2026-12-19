/*
 * Copyright (C) 2023 Paranoid Android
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

package org.lineageos.settings.speaker

import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import org.lineageos.settings.R
import java.io.IOException

class ClearSpeakerFragment :
    SettingsBasePreferenceFragment(),
    Preference.OnPreferenceChangeListener {

    private val mHandler = Handler(Looper.getMainLooper())
    private var mMediaPlayer: MediaPlayer? = null
    private var mClearSpeakerPref: SwitchPreferenceCompat? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.clear_speaker_settings)

        mClearSpeakerPref = findPreference<SwitchPreferenceCompat>(PREF_CLEAR_SPEAKER)?.apply {
            onPreferenceChangeListener = this@ClearSpeakerFragment
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        if (preference === mClearSpeakerPref) {
            val value = newValue as Boolean
            if (value && startPlaying()) {
                mHandler.removeCallbacksAndMessages(null)
                mHandler.postDelayed({ stopPlaying() }, PLAY_DURATION_MS)
                return true
            }
        }
        return false
    }

    override fun onStop() {
        super.onStop()
        stopPlaying()
    }

    fun startPlaying(): Boolean {
        activity?.volumeControlStream = AudioManager.STREAM_MUSIC
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            isLooping = true
        }
        mMediaPlayer = player
        return try {
            resources.openRawResourceFd(R.raw.clear_speaker_sound).use { afd ->
                player.setDataSource(afd)
                player.setVolume(1.0f, 1.0f)
                player.prepare()
                player.start()
                mClearSpeakerPref?.isEnabled = false
            }
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to play speaker clean sound!", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Failed to play speaker clean sound!", e)
            false
        }
    }

    fun stopPlaying() {
        mMediaPlayer?.let { player ->
            if (player.isPlaying) {
                try {
                    player.stop()
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Failed to stop media player!", e)
                } finally {
                    player.reset()
                    player.release()
                    mMediaPlayer = null
                }
            }
        }
        mClearSpeakerPref?.isEnabled = true
        mClearSpeakerPref?.isChecked = false
    }

    companion object {
        private const val TAG = "ClearSpeakerFragment"
        private const val PREF_CLEAR_SPEAKER = "clear_speaker_pref"
        private const val PLAY_DURATION_MS = 30000L
    }
}
