package org.lineageos.settings.resolution

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity

class SmartResolutionActivity : CollapsingToolbarBaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                    SmartResolutionFragment(),
                    TAG_FRAGMENT
                )
                .commit()
        }
    }

    companion object {
        private const val TAG_FRAGMENT = "smart_resolution"
    }
}
