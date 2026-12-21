package org.lineageos.settings.resolution

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class PerAppResolutionActivity : CollapsingToolbarBaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    PerAppResolutionFragment(),
                    TAG_FRAGMENT
                )
                .commit()
        }
    }

    companion object {
        private const val TAG_FRAGMENT = "per_app_resolution"
    }
}
