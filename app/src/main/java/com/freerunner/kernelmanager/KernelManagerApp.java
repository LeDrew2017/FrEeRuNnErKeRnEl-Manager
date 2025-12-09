package com.freerunner.kernelmanager;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import android.util.Log;

import com.freerunner.kernelmanager.utils.Natives;
import com.topjohnwu.superuser.Shell;

public class KernelManagerApp extends Application {
    public static final String CHANNEL_ID = "boot_channel";
    private static final String TAG = "KernelManagerApp";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Shell.enableVerboseLogging = BuildConfig.DEBUG;
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_REDIRECT_STDERR)
                .setTimeout(10)
        );

        try {
            int version = Natives.getVersion();
            Log.i(TAG, "KernelSU/SukiSU Version: " + version);
            boolean isManager = Natives.becomeManager(getPackageName());
            Log.i(TAG, "Is Root Manager: " + isManager);

        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "Failed to load KernelSU native library", e);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Boot Service",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Notifications for boot script execution");

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}
