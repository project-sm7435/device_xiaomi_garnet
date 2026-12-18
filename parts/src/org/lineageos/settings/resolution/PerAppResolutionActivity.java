package org.lineageos.settings.resolution;

import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

public class PerAppResolutionActivity extends CollapsingToolbarBaseActivity {

    private static final String TAG_FRAGMENT = "per_app_resolution";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                            new PerAppResolutionFragment(), TAG_FRAGMENT)
                    .commit();
        }
    }
}
