package com.alch3my.fx;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(intent.getAction())
                && UserHandle.SYSTEM.equals(android.os.Process.myUserHandle())) {
            context.startService(new Intent(context, ResonanceEngineService.class));
        }
    }
}
