package org.ardentos.parts;

import android.content.ContentResolver;
import android.content.Context;
import android.content.om.IOverlayManager;
import android.content.om.OverlayInfo;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceFragmentCompat;

import org.json.JSONException;
import org.json.JSONObject;

public class StyleActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new StyleFragment();
    }

    public static class StyleFragment extends PreferenceFragmentCompat {
        private static final String TAG = "ArdentStyle";
        private static final String THEME_KEY = "theme_customization_overlay_packages";
        private static final String K = "android.theme.customization.";
        private static final String[] COLOR_KEYS = {"system_palette", "accent_color",
                "theme_style", "color_source", "color_index", "color_both"};

        // key -> {seed color, Monet style}
        private static final String[] ACCENTS = {"ember", "amber", "ocean", "forest", "orchid", "graphite"};
        private static final String[] SEEDS = {"E8502A", "FFB347", "378ADD", "639922", "7F77DD", "878787"};
        private static final String[] STYLES = {"VIBRANT", "TONAL_SPOT", "TONAL_SPOT",
                "TONAL_SPOT", "TONAL_SPOT", "MONOCHROMATIC"};

        private static final String QS_SOFT = "org.ardentos.overlay.qs.soft";
        private static final String QS_PILL = "org.ardentos.overlay.qs.pill";

        private ListPreference mAccent;
        private ListPreference mQsShape;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.style, rootKey);
            mAccent = findPreference("accent");
            mQsShape = findPreference("qs_shape");
            mAccent.setOnPreferenceChangeListener((p, v) -> {
                setAccent((String) v);
                refresh();
                return false;
            });
            mQsShape.setOnPreferenceChangeListener((p, v) -> {
                setQsShape((String) v);
                refresh();
                return false;
            });
        }

        @Override
        public void onResume() {
            super.onResume();
            refresh();
        }

        private void refresh() {
            String accent = currentAccent();
            if (accent == null) {
                mAccent.setValue(null);
                mAccent.setSummary(R.string.accent_custom);
            } else {
                mAccent.setValue(accent);
                mAccent.setSummary(mAccent.getEntry());
            }
            mQsShape.setValue(currentQsShape());
            mQsShape.setSummary(mQsShape.getEntry());
        }

        private JSONObject readTheme() {
            String s = Settings.Secure.getString(getResolver(), THEME_KEY);
            try {
                return TextUtils.isEmpty(s) ? new JSONObject() : new JSONObject(s);
            } catch (JSONException e) {
                return new JSONObject();
            }
        }

        private ContentResolver getResolver() {
            return requireContext().getContentResolver();
        }

        /** Returns the preset key, "wallpaper", or null for a custom color. */
        private String currentAccent() {
            JSONObject t = readTheme();
            if (!"preset".equals(t.optString(K + "color_source"))) {
                return "wallpaper";
            }
            String seed = t.optString(K + "system_palette").toUpperCase();
            if (seed.length() == 8) seed = seed.substring(2);
            for (int i = 0; i < ACCENTS.length; i++) {
                if (SEEDS[i].equals(seed)) return ACCENTS[i];
            }
            return null;
        }

        private void setAccent(String key) {
            JSONObject t = readTheme();
            try {
                // keep fonts/icon shapes etc. from Wallpaper and style, replace only the colors
                for (String k : COLOR_KEYS) t.remove(K + k);
                t.put(K + "color_both", "1");
                if ("wallpaper".equals(key)) {
                    t.put(K + "color_source", "home_wallpaper");
                } else {
                    for (int i = 0; i < ACCENTS.length; i++) {
                        if (ACCENTS[i].equals(key)) {
                            t.put(K + "color_source", "preset");
                            t.put(K + "system_palette", SEEDS[i]);
                            t.put(K + "theme_style", STYLES[i]);
                        }
                    }
                }
                t.put("_applied_timestamp", System.currentTimeMillis());
            } catch (JSONException e) {
                Log.e(TAG, "Failed to build theme", e);
                return;
            }
            Settings.Secure.putString(getResolver(), THEME_KEY, t.toString());
        }

        private static IOverlayManager om() {
            return IOverlayManager.Stub.asInterface(
                    ServiceManager.getService(Context.OVERLAY_SERVICE));
        }

        private static boolean enabled(String pkg) {
            try {
                OverlayInfo info = om().getOverlayInfo(pkg, UserHandle.USER_SYSTEM);
                return info != null && info.isEnabled();
            } catch (RemoteException e) {
                return false;
            }
        }

        private String currentQsShape() {
            if (enabled(QS_PILL)) return "pill";
            if (enabled(QS_SOFT)) return "soft";
            return "default";
        }

        private void setQsShape(String shape) {
            try {
                IOverlayManager om = om();
                om.setEnabled(QS_SOFT, "soft".equals(shape), UserHandle.USER_SYSTEM);
                om.setEnabled(QS_PILL, "pill".equals(shape), UserHandle.USER_SYSTEM);
            } catch (RemoteException | SecurityException | IllegalStateException e) {
                Log.e(TAG, "Failed to switch QS shape", e);
            }
        }
    }
}
