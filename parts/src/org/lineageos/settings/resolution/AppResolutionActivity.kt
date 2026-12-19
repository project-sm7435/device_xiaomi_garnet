package org.lineageos.settings.resolution

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class AppResolutionActivity : CollapsingToolbarBaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    AppResolutionFragment(),
                    TAG_FRAGMENT
                )
                .commit()
        }
    }

    companion object {
        private const val TAG_FRAGMENT = "app_resolution_picker"
    }
}
