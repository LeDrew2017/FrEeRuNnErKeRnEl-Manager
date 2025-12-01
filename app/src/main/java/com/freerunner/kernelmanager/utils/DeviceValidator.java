package com.freerunner.kernelmanager.utils;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import timber.log.Timber;

public class DeviceValidator {

    private static volatile DeviceValidator INSTANCE;

    private static final Set<String> SUPPORTED_DEVICES = new HashSet<>(Arrays.asList(
            "beyond0lte",
            "beyond1lte",
            "beyond2lte",
            "beyondx",
            "d1",
            "d1x",
            "d2s",
            "d2x",
            "f62"
    ));

    private static final String[] CRITICAL_PATHS = {
            "/sys/devices/system/cpu/cpufreq/policy0/scaling_governor",
            "/sys/devices/system/cpu/cpufreq/policy4/scaling_governor",
            "/sys/devices/system/cpu/cpufreq/policy6/scaling_governor",
            "/sys/class/thermal/thermal_zone0/temp",
            "/dev/block/by-name/boot"
    };

    private final String mDeviceCodename;
    private final String mKernelVersion;

    private String mSocModel;
    private boolean mIsDeviceSupported;
    private boolean mIsKernelCompatible;
    private boolean mIsValidating = false;

    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    public interface ValidationCallback {
        void onValidationComplete(boolean isDeviceSupported, boolean isKernelCompatible);
    }

    private DeviceValidator() {
        this.mDeviceCodename = getDeviceCodenameInternal();
        this.mKernelVersion = getKernelVersionInternal();
    }

    public static DeviceValidator getInstance() {
        if (INSTANCE == null) {
            synchronized (DeviceValidator.class) {
                if (INSTANCE == null) {
                    INSTANCE = new DeviceValidator();
                }
            }
        }
        return INSTANCE;
    }

    public void validate(ValidationCallback callback) {
        if (mIsValidating) {
            Timber.w("Validation already in progress.");
            return;
        }
        mIsValidating = true;
        Timber.i("Starting device validation...");

        mExecutor.submit(() -> {
            try {
                mSocModel = getSocModelInternal();
                mIsDeviceSupported = checkDeviceSupportInternal();
                mIsKernelCompatible = checkKernelCompatibilityInternal();
            } catch (Exception e) {
                Timber.e(e, "Exception during validation background task.");
                mIsDeviceSupported = false;
                mIsKernelCompatible = false;
            } finally {
                mIsValidating = false;
                Timber.i("Validation task finished.");
                mHandler.post(() -> callback.onValidationComplete(mIsDeviceSupported, mIsKernelCompatible));
            }
        });
    }

    private boolean checkDeviceSupportInternal() {
        if (SUPPORTED_DEVICES.contains(mDeviceCodename)) {
            String hardware = Build.HARDWARE;
            return hardware != null && (hardware.contains("exynos9820") || hardware.contains("exynos9825"));
        }
        return false;
    }

    private boolean checkKernelCompatibilityInternal() {
        SysfsReader reader = SysfsReader.getInstance();
        for (String path : CRITICAL_PATHS) {
            if (!reader.sysfsExists(path)) {
                Timber.w("Kernel compatibility check failed: Path %s does not exist.", path);
                return false;
            }
        }
        if (!reader.sysfsExists("/sys/kernel/gpu/gpu_clock") &&
            !reader.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/cur_freq") &&
            !reader.sysfsExists("/sys/class/devfreq/devfreq0/cur_freq")) {
             Timber.w("Kernel compatibility check failed: No known GPU frequency path exists.");
             return false;
        }

        String kernelVersion = reader.readSysfs("/proc/version");
        if (kernelVersion == null || kernelVersion.isEmpty() || !kernelVersion.contains("FrEeRuNnErKeRnEl")) {
            Timber.w("Kernel compatibility check failed: 'FrEeRuNnErKeRnEl' not found in /proc/version. Found: %s", kernelVersion);
            return false;
        }

        Timber.i("Kernel compatibility check passed.");
        return true;
    }

    public boolean isDeviceSupported() {
        return mIsDeviceSupported;
    }

    public boolean isKernelCompatible() {
        return mIsKernelCompatible;
    }

    public String getDeviceCodename() {
        return mDeviceCodename != null ? mDeviceCodename : "unknown";
    }

    public String getKernelVersion() {
        return mKernelVersion != null ? mKernelVersion : "unknown";
    }

    public String getSocModel() {
        return mSocModel != null ? mSocModel : (Build.HARDWARE != null ? Build.HARDWARE : "unknown");
    }

    private String getDeviceCodenameInternal() {
        return Build.DEVICE;
    }

    private String getKernelVersionInternal() {
        return System.getProperty("os.version");
    }

    private String getSocModelInternal() {
        String hardware = Build.HARDWARE;
        if (hardware != null && (hardware.contains("exynos9820") || hardware.contains("exynos9825"))) {
            return hardware;
        }

        String socFromSysfs = SysfsReader.getInstance().readSysfs("/sys/devices/system/exynos_info/name");
        if (socFromSysfs != null && !socFromSysfs.isEmpty()) {
            return socFromSysfs;
        }

        return hardware != null ? hardware : "unknown";
    }

    public void shutdownExecutor() {
        Timber.d("Shutting down DeviceValidator ExecutorService.");
        mExecutor.shutdown();
        try {
            if (!mExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                mExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
