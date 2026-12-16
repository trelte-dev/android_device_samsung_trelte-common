package org.ardentos.parts;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemProperties;
import android.widget.Toast;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import java.io.BufferedReader;
import java.io.FileReader;

public class ProximityFragment extends PreferenceFragmentCompat implements SensorEventListener {
    private static final String RAW = "/sys/class/sensors/proximity_sensor/raw_data";
    private static final String THRESH = "/sys/class/sensors/proximity_sensor/thresh_high";
    private static final String PROP_HI = "persist.ardent.prox_hi";
    private static final String PROP_LO = "persist.ardent.prox_lo";
    private static final int STOCK_HI = 130;
    private static final int STOCK_LO = 90;
    private static final int MAX_BASELINE = 220;
    private static final int SAMPLES = 20;

    // UI on the main thread, sysfs reads on a worker: they go through the SSP hub and are slow
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private HandlerThread mWorkerThread;
    private Handler mWorker;

    private Preference mLive, mThresh, mCalibrate;
    private SensorManager mSensorManager;
    private Sensor mProximity;
    private volatile boolean mNear;
    private boolean mCalibrating;

    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            final int raw = readInt(RAW);
            mMain.post(() -> showLive(raw));
            mWorker.postDelayed(this, 500);
        }
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.proximity, rootKey);
        mWorkerThread = new HandlerThread("ArdentPartsIO");
        mWorkerThread.start();
        mWorker = new Handler(mWorkerThread.getLooper());

        mLive = findPreference("prox_live");
        mThresh = findPreference("prox_thresh");
        mCalibrate = findPreference("prox_calibrate");
        mCalibrate.setOnPreferenceClickListener(p -> {
            calibrate();
            return true;
        });
        findPreference("prox_reset").setOnPreferenceClickListener(p -> {
            applyThresholds(STOCK_HI, STOCK_LO);
            toast(getString(R.string.prox_reset_done));
            return true;
        });

        mSensorManager = requireContext().getSystemService(SensorManager.class);
        mProximity = mSensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
    }

    @Override
    public void onResume() {
        super.onResume();
        // keep the sensor powered while this page is open, so raw_data is live
        if (mProximity != null) {
            mSensorManager.registerListener(this, mProximity, SensorManager.SENSOR_DELAY_NORMAL);
        }
        mWorker.post(mTick);
        updateThresholds();
    }

    @Override
    public void onPause() {
        super.onPause();
        mSensorManager.unregisterListener(this);
        mWorker.removeCallbacksAndMessages(null);
        mMain.removeCallbacksAndMessages(null);
        mCalibrating = false;
        mCalibrate.setEnabled(true);
        mCalibrate.setSummary(R.string.prox_calibrate_summary);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mWorkerThread != null) mWorkerThread.quitSafely();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        mNear = event.values[0] < mProximity.getMaximumRange();
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void showLive(int raw) {
        if (!isAdded()) return;
        mLive.setSummary(raw < 0 ? getString(R.string.prox_unavailable)
                : getString(R.string.prox_live_summary, raw,
                        getString(mNear ? R.string.prox_near : R.string.prox_far)));
    }

    private void updateThresholds() {
        mWorker.post(() -> {
            final String t = readLine(THRESH);
            mMain.post(() -> {
                if (!isAdded()) return;
                mThresh.setSummary(t == null ? getString(R.string.prox_unavailable)
                        : getString(R.string.prox_thresh_summary, t.trim().replace(",", " / ")));
            });
        });
    }

    private void calibrate() {
        if (mCalibrating) return;
        mCalibrating = true;
        mCalibrate.setEnabled(false);
        mCalibrate.setSummary(R.string.prox_calibrating);
        mWorker.post(() -> {
            int max = -1;
            for (int i = 0; i < SAMPLES && mCalibrating; i++) {
                int v = readInt(RAW);
                if (v > max) max = v;
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    break;
                }
            }
            final int baseline = max;
            mMain.post(() -> finishCalibration(baseline));
        });
    }

    private void finishCalibration(int baseline) {
        if (!isAdded() || !mCalibrating) return;
        mCalibrating = false;
        mCalibrate.setEnabled(true);
        mCalibrate.setSummary(R.string.prox_calibrate_summary);
        if (baseline < 0) {
            toast(getString(R.string.prox_unavailable));
            return;
        }
        if (baseline > MAX_BASELINE) {
            toast(getString(R.string.prox_blocked, baseline));
            return;
        }
        int hi = Math.max(STOCK_HI, baseline + 30);
        int lo = Math.max(STOCK_LO, baseline + 15);
        applyThresholds(hi, lo);
        toast(getString(R.string.prox_calibrated, baseline, hi, lo));
    }

    private void applyThresholds(int hi, int lo) {
        // init.samsung.rc writes these to the sensor; nothing is stored in EFS
        SystemProperties.set(PROP_LO, Integer.toString(lo));
        SystemProperties.set(PROP_HI, Integer.toString(hi));
        mMain.postDelayed(this::updateThresholds, 300);
    }

    private void toast(String msg) {
        if (isAdded()) Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
    }

    private static String readLine(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            return r.readLine();
        } catch (Exception e) {
            return null;
        }
    }

    private static int readInt(String path) {
        String s = readLine(path);
        if (s == null) return -1;
        try {
            return Integer.parseInt(s.trim().split("[,\\s]+")[0]);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
