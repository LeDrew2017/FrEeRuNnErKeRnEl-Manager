package com.freerunner.kernelmanager.utils;

import android.content.Context;
import com.freerunner.kernelmanager.models.SystemProfile;
import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.IoSchedulerSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;
import com.freerunner.kernelmanager.models.profile.PolicySettings;
import com.freerunner.kernelmanager.models.profile.VoltageSettings;
import com.topjohnwu.superuser.Shell;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProfileApplier {

    private static final String TAG = "ProfileApplier";
    private static final AtomicBoolean isApplying = new AtomicBoolean(false);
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
    public static final String VM_DIRTY_RATIO = "/proc/sys/vm/dirty_ratio";
    public static final String VM_DIRTY_BG_RATIO = "/proc/sys/vm/dirty_background_ratio";
    public static final String VM_VFS_CACHE_PRESSURE = "/proc/sys/vm/vfs_cache_pressure";

    private static RootUtils mRootUtils;
    private static SysfsReader mSysfsReader;
    private static LogManager mLogManager;

    public static boolean applyProfile(SystemProfile profile, Context context) {
        if (profile == null) {
            return false;
        }

        if (!isApplying.compareAndSet(false, true)) {
            LogManager.getInstance().w(TAG, "Apply already in progress. Skipping: " + profile.getName());
            return false;
        }

        mRootUtils = RootUtils.getInstance();
        mSysfsReader = SysfsReader.getInstance();
        mLogManager = LogManager.getInstance();

        if (mRootUtils == null || mSysfsReader == null || mLogManager == null) {
            isApplying.set(false);
            return false;
        }

        if (!Shell.getShell().isRoot()) {
            mLogManager.e(TAG, "Apply thread: Root shell is not available. Aborting apply.", null);
            isApplying.set(false);
            return false;
        }

        boolean cpuSuccess = true;
        boolean gpuSuccess = true;
        boolean memSuccess = true;

        try {
            if (profile.getCpuSettings() != null) {
                mLogManager.d(TAG, "Applying CPU settings...");
                cpuSuccess = applyCpuSettings(profile.getCpuSettings());
            }
            if (profile.getGpuSettings() != null) {
                mLogManager.d(TAG, "Applying GPU settings...");
                gpuSuccess = applyGpuSettings(profile.getGpuSettings());
            }
            if (profile.getMemorySettings() != null) {
                mLogManager.d(TAG, "Applying Memory settings...");
                memSuccess = applyMemorySettings(profile.getMemorySettings());
            }
        } catch (Exception e) {
            mLogManager.e(TAG, "Exception during profile application", e);
            isApplying.set(false);
            return false;
        }

        isApplying.set(false);
        return cpuSuccess && gpuSuccess && memSuccess;
    }

    private static boolean applyCpuSettings(CpuSettings settings) {
        boolean success = true;
        try {
            if (settings.getPolicy0() != null) {
                PolicySettings p0 = settings.getPolicy0();
                String pathGov0 = POLICY0_PATH + "/scaling_governor";
                String pathMin0 = POLICY0_PATH + "/scaling_min_freq";
                String pathMax0 = POLICY0_PATH + "/scaling_max_freq";

                if (mSysfsReader.sysfsExists(pathGov0)) {
                    success &= writeAndVerify_Normal(pathGov0, p0.getGovernor());
                }
                if (mSysfsReader.sysfsExists(pathMin0)) {
                    success &= writeAndVerify_Normal(pathMin0, String.valueOf(p0.getMin_freq()));
                }
                if (mSysfsReader.sysfsExists(pathMax0)) {
                    success &= writeAndVerify_Normal(pathMax0, String.valueOf(p0.getMax_freq()));
                }
            }

            if (settings.getPolicy4() != null) {
                PolicySettings p4 = settings.getPolicy4();
                String pathGov4 = POLICY4_PATH + "/scaling_governor";
                String pathMin4 = POLICY4_PATH + "/scaling_min_freq";
                String pathMax4 = POLICY4_PATH + "/scaling_max_freq";

                if (mSysfsReader.sysfsExists(pathGov4)) {
                    success &= writeAndVerify_Normal(pathGov4, p4.getGovernor());
                }
                if (mSysfsReader.sysfsExists(pathMin4)) {
                    success &= writeAndVerify_Normal(pathMin4, String.valueOf(p4.getMin_freq()));
                }
                if (mSysfsReader.sysfsExists(pathMax4)) {
                    success &= writeAndVerify_Normal(pathMax4, String.valueOf(p4.getMax_freq()));
                }
            }

            if (settings.getPolicy6() != null) {
                PolicySettings p6 = settings.getPolicy6();
                String pathGov6 = POLICY6_PATH + "/scaling_governor";
                String pathMin6 = POLICY6_PATH + "/scaling_min_freq";
                String pathMax6 = POLICY6_PATH + "/scaling_max_freq";

                if (mSysfsReader.sysfsExists(pathGov6)) {
                    success &= writeAndVerify_Normal(pathGov6, p6.getGovernor());
                }
                if (mSysfsReader.sysfsExists(pathMin6)) {
                    success &= writeAndVerify_Normal(pathMin6, String.valueOf(p6.getMin_freq()));
                }
                if (mSysfsReader.sysfsExists(pathMax6)) {
                    success &= writeAndVerify_Normal(pathMax6, String.valueOf(p6.getMax_freq()));
                }
            }

            if (settings.getVoltage_settings() != null) {
                VoltageSettings v = settings.getVoltage_settings();
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[0])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[0], String.valueOf(v.getLit_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[1])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[1], String.valueOf(v.getMid_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[2])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[2], String.valueOf(v.getBig_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[3])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[3], String.valueOf(v.getG3d_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[4])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[4], String.valueOf(v.getMif_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[5])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[5], String.valueOf(v.getMfc_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[6])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[6], String.valueOf(v.getNpu_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[7])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[7], String.valueOf(v.getAud_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[8])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[8], String.valueOf(v.getCam_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[9])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[9], String.valueOf(v.getCp_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[10])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[10], String.valueOf(v.getDisp_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[11])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[11], String.valueOf(v.getFsys0_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[12])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[12], String.valueOf(v.getInt_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[13])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[13], String.valueOf(v.getIntcam_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[14])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[14], String.valueOf(v.getIva_margin_percent()));
                if (mSysfsReader.sysfsExists(VOLTAGE_PATHS[15])) success &= writeAndVerify_Normal(VOLTAGE_PATHS[15], String.valueOf(v.getScore_margin_percent()));
            }
        } catch (Exception e) {
            mLogManager.e(TAG, "Exception in applyCpuSettings", e);
            success = false;
        }
        return success;
    }

    private static boolean applyGpuSettings(GpuSettings settings) {
        try {
            String pathPrefix = determineGpuPathPrefix();
            if (pathPrefix == null) {
                 mLogManager.w(TAG, "Could not find GPU path prefix. Skipping GPU apply.");
                 return false;
            }

            boolean success = true;
            String pathGov = pathPrefix + (pathPrefix.contains("devfreq") ? "governor" : "gpu_governor");
            String pathMax = pathPrefix + (pathPrefix.contains("devfreq") ? "max_freq" : "gpu_max_clock");
            String pathMin = pathPrefix + (pathPrefix.contains("devfreq") ? "min_freq" : "gpu_min_clock");

            if (settings.getGovernor() != null && mSysfsReader.sysfsExists(pathGov)) {
                success &= writeAndVerify_Special(pathGov, settings.getGovernor());
            }
            if (settings.getMin_freq() > 0 && mSysfsReader.sysfsExists(pathMin)) {
                success &= writeAndVerify_Normal(pathMin, String.valueOf(settings.getMin_freq()));
            }
            if (settings.getMax_freq() > 0 && mSysfsReader.sysfsExists(pathMax)) {
                success &= writeAndVerify_Normal(pathMax, String.valueOf(settings.getMax_freq()));
            }
            return success;
        } catch (Exception e) {
            mLogManager.e(TAG, "Exception in applyGpuSettings", e);
            return false;
        }
    }

    private static boolean applyMemorySettings(MemorySettings settings) {
        try {
            boolean success = true;
            if (settings.getSwappiness() >= 0 && mSysfsReader.sysfsExists(VM_SWAPPINESS)) {
                success &= writeAndVerify_Normal(VM_SWAPPINESS, String.valueOf(settings.getSwappiness()));
            }
            if (settings.getTcp_congestion_algo() != null && mSysfsReader.sysfsExists(TCP_CONGESTION)) {
                success &= writeAndVerify_Special(TCP_CONGESTION, settings.getTcp_congestion_algo());
            }

            if (settings.getIo_scheduler() != null) {
                IoSchedulerSettings io = settings.getIo_scheduler();
                String blockDevice = findBlockDevice();
                if (blockDevice != null) {
                    String pathIoSched = blockDevice + "/queue/scheduler";
                    String pathIoReadAhead = blockDevice + "/queue/read_ahead_kb";

                    if (io.getScheduler() != null && mSysfsReader.sysfsExists(pathIoSched)) {
                        success &= writeAndVerify_Special(pathIoSched, io.getScheduler());
                    }
                    if (io.getRead_ahead_kb() >= 0 && mSysfsReader.sysfsExists(pathIoReadAhead)) {
                        success &= writeAndVerify_Normal(pathIoReadAhead, String.valueOf(io.getRead_ahead_kb()));
                    }
                }
            }

            if (settings.getDirty_ratio() != null && settings.getDirty_ratio() >= 0 && mSysfsReader.sysfsExists(VM_DIRTY_RATIO)) {
                success &= writeAndVerify_Normal(VM_DIRTY_RATIO, String.valueOf(settings.getDirty_ratio()));
            }
            if (settings.getDirty_background_ratio() != null && settings.getDirty_background_ratio() >= 0 && mSysfsReader.sysfsExists(VM_DIRTY_BG_RATIO)) {
                success &= writeAndVerify_Normal(VM_DIRTY_BG_RATIO, String.valueOf(settings.getDirty_background_ratio()));
            }
            if (settings.getVfs_cache_pressure() != null && settings.getVfs_cache_pressure() >= 0 && mSysfsReader.sysfsExists(VM_VFS_CACHE_PRESSURE)) {
                success &= writeAndVerify_Normal(VM_VFS_CACHE_PRESSURE, String.valueOf(settings.getVfs_cache_pressure()));
            }

            return success;
        } catch (Exception e) {
            mLogManager.e(TAG, "Exception in applyMemorySettings", e);
            return false;
        }
    }

    private static String findBlockDevice() {
        if (mSysfsReader == null) return null;
        String[] blockDevices = {
            "/sys/block/sda",
            "/sys/block/sdb",
            "/sys/block/mmcblk0",
            "/sys/block/mmcblk1"
        };
        for (String device : blockDevices) {
            if (mSysfsReader.sysfsExists(device + "/queue/scheduler")) {
                return device;
            }
        }
        return null;
    }

    private static String determineGpuPathPrefix() {
         if (mSysfsReader == null) return null;
         if (mSysfsReader.sysfsExists("/sys/kernel/gpu/gpu_governor")) {
             return "/sys/kernel/gpu/";
         } else if (mSysfsReader.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor")) {
             return "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/";
         } else if (mSysfsReader.sysfsExists("/sys/class/devfreq/devfreq0/governor")) {
             return "/sys/class/devfreq/devfreq0/";
         }
         return null;
    }

    private static String extractCurrentAlgo(String line) {
        if (line == null || line.isEmpty()) return "";
        Matcher matcher = Pattern.compile("\\[(.*?)\\]").matcher(line);
        if (matcher.find() && matcher.groupCount() >= 1) return matcher.group(1);
        String[] parts = line.split(" ");
        return parts.length > 0 ? parts[0] : "";
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean writeAndVerify_Normal(String path, String value) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (!mSysfsReader.sysfsExists(path)) {
            return true;
        }
        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            boolean writeSuccess = mRootUtils.writeToFile(path, value);
            if (!writeSuccess) {
                if (attempt < maxRetries) {
                    sleep(WRITE_VERIFY_DELAY_MS);
                    continue;
                } else {
                    mLogManager.e(TAG, "Write FAILED for " + path + ". Value: " + value, null);
                    return false;
                }
            }
            sleep(WRITE_VERIFY_DELAY_MS);
            mSysfsReader.clearCache(path);
            String readValue = mSysfsReader.readSysfs(path).trim();
            String expectedValue = value.trim();
            boolean verified = readValue.contains(expectedValue);
            if (verified) {
                return true;
            } else {
                if (attempt < maxRetries) {
                    sleep(WRITE_VERIFY_DELAY_MS);
                } else {
                    mLogManager.e(TAG, "Verify FAILED for " + path + ". Wrote: '" + expectedValue + "', Read: '" + readValue + "'", null);
                }
            }
        }
        return false;
    }

    private static boolean writeAndVerify_Special(String path, String value) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (!mSysfsReader.sysfsExists(path)) {
            return true;
        }
        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            boolean writeSuccess = mRootUtils.executeWriteCommand(path, value);
            if (!writeSuccess) {
                if (attempt < maxRetries) {
                    sleep(WRITE_VERIFY_DELAY_MS);
                    continue;
                } else {
                    mLogManager.e(TAG, "Write FAILED for " + path + ". Value: " + value, null);
                    return false;
                }
            }
            sleep(WRITE_VERIFY_DELAY_MS);
            mSysfsReader.clearCache(path);
            String readValue = mSysfsReader.readSysfs(path).trim();
            String expectedValue = value.trim();
            boolean verified = extractCurrentAlgo(readValue).equalsIgnoreCase(expectedValue);
            if (verified) {
                return true;
            } else {
                if (attempt < maxRetries) {
                    sleep(WRITE_VERIFY_DELAY_MS);
                } else {
                    mLogManager.e(TAG, "Verify FAILED for " + path + ". Wrote: '" + expectedValue + "', Read: '" + readValue + "'", null);
                }
            }
        }
        return false;
    }
}
