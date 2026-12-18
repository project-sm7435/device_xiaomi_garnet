package org.lineageos.settings.resolution;

import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

public class SmartResolutionActivity extends CollapsingToolbarBaseActivity {

    private static final String TAG_FRAGMENT = "smart_resolution";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                            new SmartResolutionFragment(), TAG_FRAGMENT)
                    .commit();
        }
    }
}
