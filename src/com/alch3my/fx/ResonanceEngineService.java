package com.alch3my.fx;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.audiofx.DynamicsProcessing;
import android.os.IBinder;
import android.os.SystemProperties;
import android.util.Log;

public class ResonanceEngineService extends Service {
    private static final String TAG = "Alch3myFX_Engine";
    private DynamicsProcessing mDynamicsEngine;
    private ResonanceReceiver mReceiver;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "Initializing Quantum Dynamics Engine...");

        // Listen for the UI Toggle Switch
        mReceiver = new ResonanceReceiver();
        IntentFilter filter = new IntentFilter("com.alch3my.fx.ACTION_UPDATE_STATE");
        registerReceiver(mReceiver, filter, Context.RECEIVER_EXPORTED);

        applyDynamicsProcessing();

        // Match the saved public system state on boot
        boolean isActive = SystemProperties.getBoolean("persist.sys.alch3my.resonance", true);
        if (mDynamicsEngine != null) {
            mDynamicsEngine.setEnabled(isActive);
        }
    }

    private void applyDynamicsProcessing() {
        try {
            int channelCount = 2;

            // 1. PreEQ (432Hz + Warmth)
            DynamicsProcessing.Eq preEq = new DynamicsProcessing.Eq(true, true, 3);
            preEq.getBand(0).setCutoffFrequency(200f);
            preEq.getBand(0).setGain(1.5f);
            preEq.getBand(1).setCutoffFrequency(432f);
            preEq.getBand(1).setGain(3.0f);
            preEq.getBand(2).setCutoffFrequency(4000f);
            preEq.getBand(2).setGain(-2.0f);

            // 2. Brickwall Limiter (Theta-State)
            DynamicsProcessing.Limiter limiter = new DynamicsProcessing.Limiter(
                    true, true, 0, 2.0f, 150.0f, 10.0f, -6.0f, 0.0f
            );

            // 3. Construct Master Matrix
            // Constructor requires: inputGain, preEqInUse, preEqBandCount, mbcInUse, mbcBandCount, postEqInUse, postEqBandCount, limiterInUse
            DynamicsProcessing.Channel channelConfig = new DynamicsProcessing.Channel(
                    0.0f,   /* inputGain */
                    true,   /* preEqInUse */
                    3,      /* preEqBandCount */
                    false,  /* mbcInUse */
                    0,      /* mbcBandCount */
                    false,  /* postEqInUse */
                    0,      /* postEqBandCount */
                    true    /* limiterInUse */
            );

            // Attach the stages to the configured channel
            channelConfig.setPreEq(preEq);
            channelConfig.setLimiter(limiter);

            DynamicsProcessing.Config config = new DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    channelCount,
                    true, 3,  /* preEq */
                    false, 0, /* mbc */
                    false, 0, /* postEq */
                    true      /* limiter */
            ).build();

            for (int ch = 0; ch < channelCount; ch++) {
                config.setChannelTo(ch, channelConfig);
            }

            // 4. Attach to Global Session 0
            mDynamicsEngine = new DynamicsProcessing(0, 0, config);
            Log.i(TAG, "Quantum Dynamics Matrix Built successfully.");

        } catch (Exception e) {
            Log.e(TAG, "Failed to attach DynamicsProcessing.", e);
        }
    }

    // Inner class to intercept the UI broadcasts
    private class ResonanceReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("com.alch3my.fx.ACTION_UPDATE_STATE".equals(intent.getAction())) {
                boolean state = intent.getBooleanExtra("resonance_state", true);
                if (mDynamicsEngine != null) {
                    mDynamicsEngine.setEnabled(state);
                    Log.i(TAG, "Resonance Matrix toggled to: " + (state ? "TUNED" : "STANDARD"));
                }
            }
        }
    }

    @Override
    public void onDestroy() {
        if (mReceiver != null) unregisterReceiver(mReceiver);
        if (mDynamicsEngine != null) {
            mDynamicsEngine.setEnabled(false);
            mDynamicsEngine.release();
        }
        super.onDestroy();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) { return START_STICKY; }
    @Override
    public IBinder onBind(Intent intent) { return null; }
}
