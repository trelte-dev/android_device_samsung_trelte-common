package org.ardentos.parts;

import android.app.AlertDialog;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.util.Log;
import android.view.Display;
import android.view.IWindowManager;
import android.view.WindowManagerGlobal;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

public class DisplayActivity extends BasePartsActivity {
    @Override
    protected Fragment createFragment() {
        return new DisplayFragment();
    }

    public static class DisplayFragment extends PreferenceFragmentCompat {
        private static final String TAG = "ArdentDisplay";
        private static final String PROP_GPU = "persist.trelte.gpu_composition";
        private static final String MAX = "max";
        private static final String BALANCED = "balanced";
        private static final int REVERT_SECONDS = 10;
        private static final int D = Display.DEFAULT_DISPLAY;

        private final Handler mHandler = new Handler(Looper.getMainLooper());
        private ListPreference mResolution;
        private SwitchPreferenceCompat mGpu;
        private AlertDialog mConfirm;
        private int mSecondsLeft;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.display, rootKey);
            mResolution = findPreference("resolution");
            mResolution.setOnPreferenceChangeListener((p, v) -> {
                String previous = currentMode();
                String target = (String) v;
                if (!target.equals(previous) && apply(target)) {
                    confirm(previous);
                }
                refresh();
                return false;
            });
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
            refresh();
        }

        @Override
        public void onDestroy() {
            super.onDestroy();
            mHandler.removeCallbacksAndMessages(null);
            if (mConfirm != null) mConfirm.dismiss();
        }

        private void refresh() {
            mResolution.setValue(currentMode());
            mResolution.setSummary(mResolution.getEntry());
            mGpu.setChecked(SystemProperties.getBoolean(PROP_GPU, true));
        }

        private static IWindowManager wm() {
            return WindowManagerGlobal.getWindowManagerService();
        }

        private String currentMode() {
            try {
                Point base = new Point();
                Point initial = new Point();
                wm().getBaseDisplaySize(D, base);
                wm().getInitialDisplaySize(D, initial);
                return Math.min(base.x, base.y) < Math.min(initial.x, initial.y) ? BALANCED : MAX;
            } catch (RemoteException e) {
                return MAX;
            }
        }

        private boolean apply(String mode) {
            try {
                if (MAX.equals(mode)) {
                    wm().clearForcedDisplaySize(D);
                    wm().clearForcedDisplayDensityForUser(D, UserHandle.USER_CURRENT);
                } else {
                    // Balanced = 3/4 of the native size and density (1080x1920 @ 420 on the Note 4)
                    Point initial = new Point();
                    wm().getInitialDisplaySize(D, initial);
                    int density = SystemProperties.getInt("ro.sf.lcd_density", 560);
                    wm().setForcedDisplaySize(D, initial.x * 3 / 4, initial.y * 3 / 4);
                    wm().setForcedDisplayDensityForUser(D, density * 3 / 4, UserHandle.USER_CURRENT);
                }
                return true;
            } catch (RemoteException e) {
                Log.e(TAG, "Failed to set resolution", e);
                return false;
            }
        }

        private void confirm(String previous) {
            mSecondsLeft = REVERT_SECONDS;
            mConfirm = new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.res_confirm_title)
                    .setMessage(getString(R.string.res_confirm_msg, mSecondsLeft))
                    .setCancelable(false)
                    .setPositiveButton(R.string.res_keep, (d, w) -> {
                        mHandler.removeCallbacksAndMessages(null);
                        refresh();
                    })
                    .setNegativeButton(R.string.res_revert, (d, w) -> revert(previous))
                    .show();
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    mSecondsLeft--;
                    if (mSecondsLeft <= 0) {
                        if (mConfirm != null) mConfirm.dismiss();
                        revert(previous);
                        return;
                    }
                    if (mConfirm != null) {
                        mConfirm.setMessage(getString(R.string.res_confirm_msg, mSecondsLeft));
                    }
                    mHandler.postDelayed(this, 1000);
                }
            }, 1000);
        }

        private void revert(String previous) {
            mHandler.removeCallbacksAndMessages(null);
            apply(previous);
            if (isAdded()) refresh();
        }
    }
}
