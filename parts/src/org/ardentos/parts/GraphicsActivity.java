package org.ardentos.parts;

import android.os.Bundle;
import android.os.SystemProperties;

import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

public class GraphicsActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new GraphicsFragment();
    }

    public static class GraphicsFragment extends PreferenceFragmentCompat {
        private static final String PROP_GPU = "persist.trelte.gpu_composition";
        private SwitchPreferenceCompat mGpu;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.graphics, rootKey);
            mGpu = findPreference("gpu_composition");
            mGpu.setOnPreferenceChangeListener((p, v) -> {
                // init.power.rc applies it live through SurfaceFlinger
                SystemProperties.set(PROP_GPU, ((Boolean) v) ? "1" : "0");
                return true;
            });
        }

        @Override
        public void onResume() {
            super.onResume();
            mGpu.setChecked(SystemProperties.getBoolean(PROP_GPU, true));
        }
    }
}
