package org.ardentos.parts;

import android.os.Bundle;
import android.os.SystemProperties;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

public class PerformanceActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new PerformanceFragment();
    }

    /** init.power.rc applies the profile from persist.ardent.perf_profile. */
    public static class PerformanceFragment extends PreferenceFragmentCompat {
        private static final String PROP = "persist.ardent.perf_profile";
        private ListPreference mProfile;
        private Preference mInfo;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.performance, rootKey);
            mProfile = findPreference("perf_profile");
            mInfo = findPreference("perf_info");
            mProfile.setOnPreferenceChangeListener((p, v) -> {
                SystemProperties.set(PROP, (String) v);
                refresh((String) v);
                return false;
            });
        }

        @Override
        public void onResume() {
            super.onResume();
            refresh(SystemProperties.get(PROP, "balanced"));
        }

        private void refresh(String profile) {
            mProfile.setValue(profile);
            mProfile.setSummary(mProfile.getEntry());
            int desc = "battery".equals(profile) ? R.string.perf_battery_desc
                    : "performance".equals(profile) ? R.string.perf_performance_desc
                    : R.string.perf_balanced_desc;
            mInfo.setSummary(desc);
        }
    }
}
