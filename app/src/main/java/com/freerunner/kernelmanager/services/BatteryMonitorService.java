package com.freerunner.kernelmanager.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.freerunner.kernelmanager.MainActivity;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.utils.RootUtils;

import java.util.Locale;

import timber.log.Timber;

public class BatteryMonitorService extends Service {

    private Handler handler;
    private HandlerThread handlerThread;
    private Runnable dataCollectionRunnable;
    private PowerManager.WakeLock wakeLock;
    private RootUtils mRootUtils;

    private static final int NOTIFICATION_ID = 1001;
    private static final String CHANNEL_ID = "battery_monitor_channel";
    public static final String ACTION_STOP_SERVICE = "com.freerunner.kernelmanager.ACTION_STOP_BATTERY_SERVICE";
    private static final int UPDATE_INTERVAL_MS = 2000;

    private String batteryTempPath;

    private static final String PATH_CURRENT_NOW = "/sys/class/power_supply/battery/current_now";
    private static final String PATH_VOLTAGE_NOW = "/sys/class/power_supply/battery/voltage_now";
    private static final String PATH_CAPACITY = "/sys/class/power_supply/battery/capacity";
    private static final String PATH_STATUS = "/sys/class/power_supply/battery/status";
    private static final String PATH_HEALTH = "/sys/class/power_supply/battery/health"; // Added Path
    private static final String PATH_USB_TYPE = "/sys/class/power_supply/usb/type";
    private static final String PATH_AC_TYPE = "/sys/class/power_supply/ac/type";

    @Override
    public void onCreate() {
        super.onCreate();
        Timber.i("BatteryMonitorService: onCreate");

        mRootUtils = RootUtils.getInstance();
        batteryTempPath = discoverBatteryThermalZone();
        createNotificationChannel();

        Notification notification = buildNotification("Starting...", 0, 0, 0, 0, "N/A");
        startForeground(NOTIFICATION_ID, notification);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KernelManager::BatteryMonitorWakelock");
            if (wakeLock != null && !wakeLock.isHeld()) {
                wakeLock.acquire(UPDATE_INTERVAL_MS * 10);
            }
        }

        handlerThread = new HandlerThread("BatteryMonitorThread");
        handlerThread.start();
        handler = new Handler(handlerThread.getLooper());

        startDataCollection();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP_SERVICE.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private void startDataCollection() {
        dataCollectionRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    collectBatteryData();
                } catch (Exception e) {
                    Timber.e(e, "Error in data collection");
                }
                handler.postDelayed(this, UPDATE_INTERVAL_MS);
            }
        };
        handler.post(dataCollectionRunnable);
    }

    private void collectBatteryData() {
        long current = readLongFromPath(PATH_CURRENT_NOW, 0);
        long voltage = readLongFromPath(PATH_VOLTAGE_NOW, 0);
        long capacity = readLongFromPath(PATH_CAPACITY, 0);
        long temp = batteryTempPath != null ? readLongFromPath(batteryTempPath, 0) : 0;
        String status = readStringFromPath(PATH_STATUS, "N/A");
        String health = readStringFromPath(PATH_HEALTH, "N/A"); // Read Health

        float currentMA = current;
        float voltageV = voltage / 1000000f;
        float tempC = temp > 1000 ? temp / 1000f : (temp > 100 ? temp / 10f : temp);

        String chargerType = readStringFromPath(PATH_USB_TYPE, "");
        if (chargerType.isEmpty() || "Unknown".equalsIgnoreCase(chargerType)) {
             chargerType = readStringFromPath(PATH_AC_TYPE, "");
        }

        String fullStatus = status;
        if (!chargerType.isEmpty() && !"Unknown".equalsIgnoreCase(chargerType) && "Charging".equalsIgnoreCase(status)) {
            fullStatus = status + " (" + chargerType + ")";
        }

        updateNotification(fullStatus, currentMA, voltageV, tempC, (int) capacity, health);
    }

    private String discoverBatteryThermalZone() {
        for (int i = 0; i < 20; i++) {
            String typePath = "/sys/class/thermal/thermal_zone" + i + "/type";
            String content = mRootUtils.readFromFile(typePath);
            if (content != null && content.trim().equalsIgnoreCase("battery")) {
                return "/sys/class/thermal/thermal_zone" + i + "/temp";
            }
        }
        return null;
    }

    private long readLongFromPath(String path, long defaultValue) {
        String content = mRootUtils.readFromFile(path);
        if (content == null || content.isEmpty()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(content.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String readStringFromPath(String path, String defaultValue) {
        String content = mRootUtils.readFromFile(path);
        return (content == null || content.isEmpty()) ? defaultValue : content.trim();
    }

    private Notification buildNotification(String status, float current, float voltage, float temp, int capacity, String health) {
        String contentText = String.format(Locale.US, "🔋 %d%% • %s", capacity, status);
        String bigText = String.format(Locale.US,
                "🔋 %d%% • %s\n⚡ %.0f mA • %.2fV\n🌡️ %.0f°C ❤️ %s",
                capacity, status, current, voltage, temp, health);

        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, BatteryMonitorService.class);
        stopIntent.setAction(ACTION_STOP_SERVICE);
        PendingIntent stopPendingIntent = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("⚡ Battery Monitor")
                .setContentText(contentText)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(bigText))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pendingIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
                .build();
    }

    private void updateNotification(String status, float current, float voltage, float temp, int capacity, String health) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            Notification notification = buildNotification(status, current, voltage, temp, capacity, health);
            manager.notify(NOTIFICATION_ID, notification);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Battery Monitoring",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Shows live battery statistics");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Timber.i("BatteryMonitorService: onDestroy");
        if (handler != null) {
            handler.removeCallbacks(dataCollectionRunnable);
        }
        if (handlerThread != null) {
            handlerThread.quitSafely();
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        stopForeground(true);
    }
}
