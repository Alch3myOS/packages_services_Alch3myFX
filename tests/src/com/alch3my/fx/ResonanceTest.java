package com.alch3my.fx;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assume.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.Intent;
import android.media.audiofx.DynamicsProcessing;
import android.os.Process;
import android.os.ResultReceiver;
import android.os.UserHandle;

import androidx.test.runner.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;

@RunWith(AndroidJUnit4.class)
public class ResonanceTest {
    @Test
    public void receiverForwardsUpdateAndQueryToSystemService() {
        assumeTrue(UserHandle.SYSTEM.equals(Process.myUserHandle()));
        for (String action : new String[] {
                StateReceiver.ACTION_UPDATE_STATE, StateReceiver.ACTION_QUERY_STATE}) {
            Context context = mock(Context.class);
            when(context.getPackageName()).thenReturn("com.alch3my.fx");
            ResultReceiver result = new ResultReceiver(null);
            Intent request = new Intent(action).putExtra(StateReceiver.EXTRA_RESULT_RECEIVER, result);

            new StateReceiver().onReceive(context, request);

            ArgumentCaptor<Intent> serviceIntent = ArgumentCaptor.forClass(Intent.class);
            verify(context).startService(serviceIntent.capture());
            assertEquals(action, serviceIntent.getValue().getAction());
            assertEquals(ResonanceEngineService.class.getName(),
                    serviceIntent.getValue().getComponent().getClassName());
            assertSame(result, serviceIntent.getValue().getParcelableExtra(
                    StateReceiver.EXTRA_RESULT_RECEIVER, ResultReceiver.class));
        }
    }

    @Test
    public void receiverIgnoresOtherActions() {
        Context context = mock(Context.class);
        new StateReceiver().onReceive(context, new Intent("com.alch3my.fx.UNKNOWN"));
        verify(context, never()).startService(any(Intent.class));
    }

    @Test
    public void statusReflectsEngineRatherThanOnlyRequestedState() {
        assertEquals(ResonanceEngineService.STATUS_OFF,
                ResonanceEngineService.getEngineStatus(false, null));
        assertEquals(ResonanceEngineService.STATUS_UNAVAILABLE,
                ResonanceEngineService.getEngineStatus(true, null));

        DynamicsProcessing engine = mock(DynamicsProcessing.class);
        when(engine.hasControl()).thenReturn(false);
        assertEquals(ResonanceEngineService.STATUS_NO_CONTROL,
                ResonanceEngineService.getEngineStatus(true, engine));

        when(engine.hasControl()).thenReturn(true);
        when(engine.getEnabled()).thenReturn(true);
        assertEquals(ResonanceEngineService.STATUS_ENABLED,
                ResonanceEngineService.getEngineStatus(false, engine));

        when(engine.getEnabled()).thenReturn(false);
        assertEquals(ResonanceEngineService.STATUS_UNAVAILABLE,
                ResonanceEngineService.getEngineStatus(true, engine));
        assertEquals(ResonanceEngineService.STATUS_OFF,
                ResonanceEngineService.getEngineStatus(false, engine));

        when(engine.hasControl()).thenThrow(new IllegalStateException());
        assertEquals(ResonanceEngineService.STATUS_UNAVAILABLE,
                ResonanceEngineService.getEngineStatus(true, engine));
    }
}
