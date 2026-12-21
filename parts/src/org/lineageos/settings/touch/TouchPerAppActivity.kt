package org.lineageos.settings.touch

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.settingslib.widget.ExpressiveDesignEnabledProvider

class TouchPerAppActivity : CollapsingToolbarBaseActivity(), ExpressiveDesignEnabledProvider {

    override fun isExpressiveDesignEnabled(): Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportFragmentManager.beginTransaction()
            .replace(
                com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                TouchPerAppFragment(),
                TAG
            )
            .commit()
    }

    companion object {
        private const val TAG = "TouchPerApp"
    }
}
