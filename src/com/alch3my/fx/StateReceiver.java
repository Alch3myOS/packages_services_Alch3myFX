package com.alch3my.fx;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.os.ResultReceiver;
import android.os.UserHandle;

public class StateReceiver extends BroadcastReceiver {
    static final String ACTION_UPDATE_STATE = "com.alch3my.fx.ACTION_UPDATE_STATE";
    static final String ACTION_QUERY_STATE = "com.alch3my.fx.ACTION_QUERY_STATE";
    static final String EXTRA_RESULT_RECEIVER = "com.alch3my.fx.extra.RESULT_RECEIVER";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (UserHandle.SYSTEM.equals(Process.myUserHandle())
                && (ACTION_UPDATE_STATE.equals(action) || ACTION_QUERY_STATE.equals(action))) {
            Intent serviceIntent = new Intent(context, ResonanceEngineService.class).setAction(action);
            ResultReceiver receiver = intent.getParcelableExtra(EXTRA_RESULT_RECEIVER,
                    ResultReceiver.class);
            if (receiver != null) {
                serviceIntent.putExtra(EXTRA_RESULT_RECEIVER, receiver);
            }
            context.startService(serviceIntent);
        }
    }
}
