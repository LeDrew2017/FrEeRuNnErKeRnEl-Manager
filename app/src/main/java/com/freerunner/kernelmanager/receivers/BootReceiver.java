package com.freerunner.kernelmanager.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import com.freerunner.kernelmanager.services.BootService;
import com.freerunner.kernelmanager.utils.Natives;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.freerunner.kernelmanager.utils.SuSFSManager;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            Log.d(TAG, "Boot completed received");

            try {
                boolean success = Natives.becomeManager(context.getPackageName());
                Log.i(TAG, "Boot registration as manager: " + success);
            } catch (Throwable t) {
                Log.e(TAG, "Failed to register as manager on boot", t);
            }

            SuSFSManager susfs = SuSFSManager.getInstance(context);
            if (susfs.isAutoStartEnabled()) {
                Log.i(TAG, "SuSFS Auto-start is enabled. Checking status...");
            }

            if (PreferencesManager.getInstance(context).isBootServiceEnabled()) {
                Intent serviceIntent = new Intent(context, BootService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent);
                } else {
                    context.startService(serviceIntent);
                }
            }
        }
    }
}
