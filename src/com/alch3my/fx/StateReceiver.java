package com.alch3my.fx;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class StateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if ("com.alch3my.fx.ACTION_UPDATE_STATE".equals(intent.getAction())) {
            context.startService(new Intent(context, ResonanceEngineService.class));
        }
    }
}
