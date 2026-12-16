package org.ardentos.parts;

import android.os.Bundle;

import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceFragmentCompat;

public class ArdentPartsActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new HubFragment();
    }

    public static class HubFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.parts_hub, rootKey);
        }
    }
}
