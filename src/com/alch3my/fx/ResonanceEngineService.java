package com.alch3my.fx;

import android.app.Service;
import android.content.Intent;
import android.media.AudioManager;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.DynamicsProcessing;
import android.os.IBinder;
import android.os.ResultReceiver;
import android.os.SystemProperties;
import android.util.Log;

public class ResonanceEngineService extends Service {
    private static final String TAG = "Alch3myFX_Engine";
    private static final String RESONANCE_PROP = "persist.sys.alch3my.resonance";
    static final int STATUS_OFF = 0;
    static final int STATUS_ENABLED = 1;
    static final int STATUS_UNAVAILABLE = 2;
    static final int STATUS_NO_CONTROL = 3;
    private DynamicsProcessing mDynamicsEngine;
    private AudioManager mAudioManager;
    private boolean mInitialized;
    private final AudioManager.AudioServerStateCallback mAudioServerCallback =
            new AudioManager.AudioServerStateCallback() {
                @Override
                public void onAudioServerDown() {
                    releaseEngine();
                }

                @Override
                public void onAudioServerUp() {
                    applyState();
                }
            };

    @Override
    public void onCreate() {
        super.onCreate();
        mAudioManager = getSystemService(AudioManager.class);
        mAudioManager.setAudioServerStateCallback(getMainExecutor(), mAudioServerCallback);
    }

    private void applyState() {
        if (!SystemProperties.getBoolean(RESONANCE_PROP, false)) {
            if (mDynamicsEngine != null) {
                try {
                    int status = mDynamicsEngine.setEnabled(false);
                    if (status != AudioEffect.SUCCESS) {
                        Log.e(TAG, "Failed to disable Resonance: " + status);
                    }
                } catch (IllegalStateException e) {
                    Log.e(TAG, "Failed to disable Resonance", e);
                }
                releaseEngine();
            }
            return;
        }
        if (mDynamicsEngine != null) return;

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

            // 2. Limiter (Theta-State)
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
            int status = mDynamicsEngine.setEnabled(true);
            if (status != AudioEffect.SUCCESS) {
                Log.e(TAG, "Failed to enable Resonance: " + status);
                releaseEngine();
                return;
            }
            mDynamicsEngine.setControlStatusListener((effect, hasControl) -> {
                if (effect != mDynamicsEngine) return;
                if (!hasControl) {
                    Log.w(TAG, "Resonance lost control of the audio effect");
                } else {
                    try {
                        mDynamicsEngine.setAllChannelsTo(channelConfig);
                        int restoreStatus = mDynamicsEngine.setEnabled(true);
                        if (restoreStatus != AudioEffect.SUCCESS) {
                            Log.e(TAG, "Failed to restore Resonance: " + restoreStatus);
                        }
                    } catch (RuntimeException e) {
                        Log.e(TAG, "Failed to restore Resonance", e);
                    }
                }
            });
            Log.i(TAG, "Resonance enabled on the output mix");
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to configure Resonance on the output mix", e);
            releaseEngine();
        }
    }

    private void releaseEngine() {
        if (mDynamicsEngine != null) {
            mDynamicsEngine.release();
            mDynamicsEngine = null;
        }
    }

    static int getEngineStatus(boolean requested, DynamicsProcessing engine) {
        if (engine == null) {
            return requested ? STATUS_UNAVAILABLE : STATUS_OFF;
        }
        try {
            if (!engine.hasControl()) {
                return STATUS_NO_CONTROL;
            }
            return engine.getEnabled() ? STATUS_ENABLED
                    : requested ? STATUS_UNAVAILABLE : STATUS_OFF;
        } catch (IllegalStateException e) {
            Log.e(TAG, "Failed to read Resonance status", e);
            return STATUS_UNAVAILABLE;
        }
    }

    @Override
    public void onDestroy() {
        mAudioManager.clearAudioServerStateCallback();
        releaseEngine();
        super.onDestroy();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!mInitialized || intent == null
                || StateReceiver.ACTION_UPDATE_STATE.equals(intent.getAction())) {
            applyState();
            mInitialized = true;
        }
        if (intent != null) {
            ResultReceiver receiver = intent.getParcelableExtra(StateReceiver.EXTRA_RESULT_RECEIVER,
                    ResultReceiver.class);
            if (receiver != null) {
                receiver.send(getEngineStatus(SystemProperties.getBoolean(RESONANCE_PROP, false),
                        mDynamicsEngine), null);
            }
        }
        return START_STICKY;
    }
    @Override
    public IBinder onBind(Intent intent) { return null; }
}
