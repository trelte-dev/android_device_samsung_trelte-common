package org.ardentos.parts;

import android.os.Bundle;
import android.os.SystemProperties;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SeekBarPreference;

import java.util.Locale;

public class AnimationsActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new AnimationsFragment();
    }

    /** Writes the persist.ardent.unlock.* properties that Ardent Launcher reads on every unlock. */
    public static class AnimationsFragment extends PreferenceFragmentCompat {
        private static final String P_STIFF = "persist.ardent.unlock.stiffness";
        private static final String P_DAMP = "persist.ardent.unlock.damping";
        private static final String P_ROW = "persist.ardent.unlock.row_delay";

        // {stiffness, bounce % (= (1 - damping) * 100), row delay ms}
        private static final String[] PRESET_KEYS = {"calm", "springy", "snappy"};
        private static final int[][] PRESETS = {{180, 20, 60}, {250, 30, 50}, {450, 15, 30}};
        private static final int[] DEFAULT = PRESETS[1];

        private ListPreference mPreset;
        private SeekBarPreference mSpeed, mBounce, mCascade;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.animations, rootKey);
            mPreset = findPreference("anim_preset");
            mSpeed = setupBar("anim_speed", 100, 600);
            mBounce = setupBar("anim_bounce", 0, 50);
            mCascade = setupBar("anim_cascade", 0, 100);

            mPreset.setOnPreferenceChangeListener((p, v) -> {
                applyPreset((String) v);
                return false;
            });
            mSpeed.setOnPreferenceChangeListener((p, v) -> {
                SystemProperties.set(P_STIFF, String.valueOf((int) v));
                refresh();
                return true;
            });
            mBounce.setOnPreferenceChangeListener((p, v) -> {
                SystemProperties.set(P_DAMP,
                        String.format(Locale.US, "%.2f", 1f - ((int) v) / 100f));
                refresh();
                return true;
            });
            mCascade.setOnPreferenceChangeListener((p, v) -> {
                SystemProperties.set(P_ROW, String.valueOf((int) v));
                refresh();
                return true;
            });
            refresh();
        }

        private SeekBarPreference setupBar(String key, int min, int max) {
            SeekBarPreference bar = findPreference(key);
            bar.setMin(min);
            bar.setMax(max);
            bar.setShowSeekBarValue(true);
            return bar;
        }

        private void applyPreset(String key) {
            for (int i = 0; i < PRESET_KEYS.length; i++) {
                if (PRESET_KEYS[i].equals(key)) {
                    int[] p = PRESETS[i];
                    SystemProperties.set(P_STIFF, String.valueOf(p[0]));
                    SystemProperties.set(P_DAMP, String.format(Locale.US, "%.2f", 1f - p[1] / 100f));
                    SystemProperties.set(P_ROW, String.valueOf(p[2]));
                }
            }
            refresh();
        }

        private static float prop(String key, float def) {
            String v = SystemProperties.get(key, "");
            try {
                return v.isEmpty() ? def : Float.parseFloat(v.trim());
            } catch (NumberFormatException e) {
                return def;
            }
        }

        private void refresh() {
            int stiff = Math.round(prop(P_STIFF, DEFAULT[0]));
            int bounce = Math.round((1f - prop(P_DAMP, 1f - DEFAULT[1] / 100f)) * 100f);
            int row = Math.round(prop(P_ROW, DEFAULT[2]));
            mSpeed.setValue(stiff);
            mBounce.setValue(bounce);
            mCascade.setValue(row);

            String key = "custom";
            for (int i = 0; i < PRESETS.length; i++) {
                int[] p = PRESETS[i];
                if (p[0] == stiff && p[1] == bounce && p[2] == row) key = PRESET_KEYS[i];
            }
            mPreset.setValue(key);
            mPreset.setSummary(mPreset.getEntry());
        }
    }
}
