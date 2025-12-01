package com.freerunner.kernelmanager.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.freerunner.kernelmanager.services.BootService;
import com.freerunner.kernelmanager.utils.PreferencesManager;

import java.util.Objects;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || intent.getAction() == null) {
            return;
        }

        String action = intent.getAction();
        if (Objects.equals(action, Intent.ACTION_BOOT_COMPLETED) ||
            Objects.equals(action, Intent.ACTION_LOCKED_BOOT_COMPLETED) ||
            Objects.equals(action, "android.intent.action.QUICKBOOT_POWERON")) {

            PreferencesManager prefs = PreferencesManager.getInstance(context);

            if (prefs.isApplyOnBootEnabled()) {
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
