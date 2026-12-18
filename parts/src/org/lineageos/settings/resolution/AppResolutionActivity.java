package org.lineageos.settings.resolution;

import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

public class AppResolutionActivity extends CollapsingToolbarBaseActivity {

    private static final String TAG_FRAGMENT = "app_resolution_picker";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                            new AppResolutionFragment(), TAG_FRAGMENT)
                    .commit();
        }
    }
}
