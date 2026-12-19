package org.lineageos.settings.touch

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.settingslib.widget.ExpressiveDesignEnabledProvider

class TouchSettingsActivity : CollapsingToolbarBaseActivity(), ExpressiveDesignEnabledProvider {

    override fun isExpressiveDesignEnabled(): Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportFragmentManager.beginTransaction()
            .replace(
                com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                TouchSettingsFragment(),
                TAG
            )
            .commit()
    }

    companion object {
        private const val TAG = "TouchSettings"
    }
}
