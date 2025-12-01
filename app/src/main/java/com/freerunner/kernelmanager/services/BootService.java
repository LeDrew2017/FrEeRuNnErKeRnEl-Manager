package com.freerunner.kernelmanager.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.freerunner.kernelmanager.MainActivity;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.SystemProfile;
import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;
import com.freerunner.kernelmanager.models.profile.VoltageSettings;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import timber.log.Timber;

public class BootService extends Service {

    private RootUtils mRootUtils;
    private SysfsReader mSysfs;
    private PreferencesManager mPrefsManager;
    private ExecutorService mExecutor;

    private static final String CHANNEL_ID = "BootServiceChannel";
    private static final int NOTIFICATION_ID = 4;
    private static final int WRITE_VERIFY_DELAY_MS = 100;

    public static final String POLICY0_PATH = "/sys/devices/system/cpu/cpufreq/policy0";
    public static final String POLICY4_PATH = "/sys/devices/system/cpu/cpufreq/policy4";
    public static final String POLICY6_PATH = "/sys/devices/system/cpu/cpufreq/policy6";
    public static final String VOLTAGE_BASE_PATH = "/sys/power/percent_margin/";
    public static final String[] VOLTAGE_PATHS = {
            VOLTAGE_BASE_PATH + "lit_margin_percent",
            VOLTAGE_BASE_PATH + "mid_margin_percent",
            VOLTAGE_BASE_PATH + "big_margin_percent",
            VOLTAGE_BASE_PATH + "g3d_margin_percent",
            VOLTAGE_BASE_PATH + "mif_margin_percent",
            VOLTAGE_BASE_PATH + "mfc_margin_percent",
            VOLTAGE_BASE_PATH + "npu_margin_percent",
            VOLTAGE_BASE_PATH + "aud_margin_percent",
            VOLTAGE_BASE_PATH + "cam_margin_percent",
            VOLTAGE_BASE_PATH + "cp_margin_percent",
            VOLTAGE_BASE_PATH + "disp_margin_percent",
            VOLTAGE_BASE_PATH + "fsys0_margin_percent",
            VOLTAGE_BASE_PATH + "int_margin_percent",
            VOLTAGE_BASE_PATH + "intcam_margin_percent",
            VOLTAGE_BASE_PATH + "iva_margin_percent",
            VOLTAGE_BASE_PATH + "score_margin_percent"
    };

    public static final String VM_SWAPPINESS = "/proc/sys/vm/swappiness";
    public static final String TCP_CONGESTION = "/proc/sys/net/ipv4/tcp_congestion_control";


    @Override
    public void onCreate() {
        super.onCreate();
        Timber.i("BootService: onCreate");
        mRootUtils = RootUtils.getInstance();
        mSysfs = SysfsReader.getInstance();
        mPrefsManager = PreferencesManager.getInstance(this);
        mExecutor = Executors.newSingleThreadExecutor();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Timber.i("BootService: onStartCommand");

        Notification notification = createNotification("Applying boot settings...");
        startForeground(NOTIFICATION_ID, notification);

        mExecutor.submit(() -> {
            applyBootSettings();
            stopSelf();
        });

        return START_NOT_STICKY;
    }

    private void applyBootSettings() {
        Timber.i("BootService: Loading boot profile...");
        SystemProfile profile = mPrefsManager.loadBootProfile();

        if (profile == null) {
            Timber.w("BootService: Boot profile not found or failed to load.");
            updateNotification("Boot profile not found.");
            return;
        }

        Timber.i("BootService: Applying settings for profile: " + profile.getName());
        boolean allSuccess = true;

        if (profile.getCpuSettings() != null) {
            Timber.i("BootService: Applying CPU settings...");
            allSuccess &= applyCpuSettingsInternal(profile.getCpuSettings());
        }
        if (profile.getGpuSettings() != null) {
            Timber.i("BootService: Applying GPU settings...");
            allSuccess &= applyGpuSettingsInternal(profile.getGpuSettings());
        }
        if (profile.getMemorySettings() != null) {
            Timber.i("BootService: Applying Memory settings...");
            allSuccess &= applyMemorySettingsInternal(profile.getMemorySettings());
        }

        if (allSuccess) {
            Timber.i("BootService: Successfully applied all boot settings.");
            updateNotification("Boot settings applied successfully.");
        } else {
            Timber.w("BootService: One or more boot settings failed to apply.");
            updateNotification("Failed to apply some boot settings.");
        }
    }

    private boolean applyCpuSettingsInternal(CpuSettings settings) {
        boolean success = true;
        String pathGov0 = POLICY0_PATH + "/scaling_governor";
        String pathMax0 = POLICY0_PATH + "/scaling_max_freq";
        String pathMin0 = POLICY0_PATH + "/scaling_min_freq";
        if (settings.getPolicy0() != null) {
            if (mSysfs.sysfsExists(pathGov0)) success &= writeAndVerify_Normal(pathGov0, settings.getPolicy0().getGovernor());
            if (mSysfs.sysfsExists(pathMin0)) success &= writeAndVerify_Normal(pathMin0, String.valueOf(settings.getPolicy0().getMin_freq()));
            if (mSysfs.sysfsExists(pathMax0)) success &= writeAndVerify_Normal(pathMax0, String.valueOf(settings.getPolicy0().getMax_freq()));
        }

        String pathGov4 = POLICY4_PATH + "/scaling_governor";
        String pathMax4 = POLICY4_PATH + "/scaling_max_freq";
        String pathMin4 = POLICY4_PATH + "/scaling_min_freq";
        if (settings.getPolicy4() != null) {
            if (mSysfs.sysfsExists(pathGov4)) success &= writeAndVerify_Normal(pathGov4, settings.getPolicy4().getGovernor());
            if (mSysfs.sysfsExists(pathMin4)) success &= writeAndVerify_Normal(pathMin4, String.valueOf(settings.getPolicy4().getMin_freq()));
            if (mSysfs.sysfsExists(pathMax4)) success &= writeAndVerify_Normal(pathMax4, String.valueOf(settings.getPolicy4().getMax_freq()));
        }

        String pathGov6 = POLICY6_PATH + "/scaling_governor";
        String pathMax6 = POLICY6_PATH + "/scaling_max_freq";
        String pathMin6 = POLICY6_PATH + "/scaling_min_freq";
        if (settings.getPolicy6() != null) {
            if (mSysfs.sysfsExists(pathGov6)) success &= writeAndVerify_Normal(pathGov6, settings.getPolicy6().getGovernor());
            if (mSysfs.sysfsExists(pathMin6)) success &= writeAndVerify_Normal(pathMin6, String.valueOf(settings.getPolicy6().getMin_freq()));
            if (mSysfs.sysfsExists(pathMax6)) success &= writeAndVerify_Normal(pathMax6, String.valueOf(settings.getPolicy6().getMax_freq()));
        }

        if (settings.getVoltage_settings() != null) {
            Timber.i("BootService: Applying Voltage settings...");
            VoltageSettings v = settings.getVoltage_settings();
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[0], String.valueOf(v.getLit_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[1], String.valueOf(v.getMid_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[2], String.valueOf(v.getBig_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[3], String.valueOf(v.getG3d_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[4], String.valueOf(v.getMif_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[5], String.valueOf(v.getMfc_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[6], String.valueOf(v.getNpu_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[7], String.valueOf(v.getAud_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[8], String.valueOf(v.getCam_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[9], String.valueOf(v.getCp_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[10], String.valueOf(v.getDisp_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[11], String.valueOf(v.getFsys0_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[12], String.valueOf(v.getInt_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[13], String.valueOf(v.getIntcam_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[14], String.valueOf(v.getIva_margin_percent()));
            success &= writeAndVerify_Normal(VOLTAGE_PATHS[15], String.valueOf(v.getScore_margin_percent()));
            Timber.i("BootService: Voltage settings application finished.");
        }
        return success;
    }

    private boolean applyGpuSettingsInternal(GpuSettings settings) {
        String pathPrefix = determineGpuPathPrefix();
        if (pathPrefix == null) return false;

        boolean success = true;
        String pathGov = pathPrefix + (pathPrefix.contains("devfreq") ? "governor" : "gpu_governor");

        if (settings.getGovernor() != null && mSysfs.sysfsExists(pathGov)) {
            success &= writeAndVerify_Special(pathGov, settings.getGovernor());
        }
        return success;
    }

    private boolean applyMemorySettingsInternal(MemorySettings settings) {
        boolean success = true;
        if (settings.getSwappiness() >= 0 && mSysfs.sysfsExists(VM_SWAPPINESS)) {
            success &= writeAndVerify_Normal(VM_SWAPPINESS, String.valueOf(settings.getSwappiness()));
        }
        if (settings.getTcp_congestion_algo() != null && mSysfs.sysfsExists(TCP_CONGESTION)) {
            success &= writeAndVerify_Special(TCP_CONGESTION, settings.getTcp_congestion_algo());
        }

        if (settings.getIo_scheduler() != null) {
            String blockDevice = findBlockDevice();
            if (blockDevice != null) {
                String pathIoSched = blockDevice + "/queue/scheduler";
                String pathIoReadAhead = blockDevice + "/queue/read_ahead_kb";
                if (settings.getIo_scheduler().getScheduler() != null && mSysfs.sysfsExists(pathIoSched)) {
                    success &= writeAndVerify_Special(pathIoSched, settings.getIo_scheduler().getScheduler());
                }
                if (settings.getIo_scheduler().getRead_ahead_kb() >= 0 && mSysfs.sysfsExists(pathIoReadAhead)) {
                    success &= writeAndVerify_Normal(pathIoReadAhead, String.valueOf(settings.getIo_scheduler().getRead_ahead_kb()));
                }
            }
        }
        return success;
    }

    private String findBlockDevice() {
        String[] blockDevices = {
                "/sys/block/sda",
                "/sys/block/sdb",
                "/sys/block/mmcblk0",
                "/sys/block/mmcblk1"
        };
        for (String device : blockDevices) {
            if (mSysfs.sysfsExists(device + "/queue/scheduler")) {
                return device;
            }
        }
        return null;
    }

    private String determineGpuPathPrefix() {
        if (mSysfs.sysfsExists("/sys/kernel/gpu/gpu_governor")) {
            return "/sys/kernel/gpu/";
        } else if (mSysfs.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor")) {
            return "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/";
        } else if (mSysfs.sysfsExists("/sys/class/devfreq/devfreq0/governor")) {
            return "/sys/class/devfreq/devfreq0/";
        }
        return null;
    }

    private boolean writeAndVerify_Normal(String path, String value) {
        if (value == null || value.isEmpty()) return true;
        if (!mSysfs.sysfsExists(path)) return true;

        for (int attempt = 1; attempt <= 3; attempt++) {
            if (mRootUtils.writeToFile(path, value)) {
                return true;
            }
        }
        Timber.w("BootService: Failed to write '%s' to '%s'", value, path);
        return false;
    }

    private boolean writeAndVerify_Special(String path, String value) {
        if (value == null || value.isEmpty()) return true;
        if (!mSysfs.sysfsExists(path)) return true;

        for (int attempt = 1; attempt <= 3; attempt++) {
            if (mRootUtils.executeWriteCommand(path, value)) {
                return true;
            }
        }
        Timber.w("BootService: Failed to write '%s' to '%s'", value, path);
        return false;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                    CHANNEL_ID,
                    "Boot Settings Service Channel",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(serviceChannel);
            }
        }
    }

    private Notification createNotification(String text) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Kernel Manager")
                .setContentText(text)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pendingIntent)
                .build();
    }

    private void updateNotification(String text) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, createNotification(text));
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
        Timber.i("BootService: onDestroy");
        mExecutor.shutdown();
    }
}
