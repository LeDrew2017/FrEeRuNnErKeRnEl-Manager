package com.freerunner.kernelmanager.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SuSFSManager {

    private static final String TAG = "SuSFSManager";
    private static final String PREFS_NAME = "susfs_config";

    private static final String KEY_UNAME = "uname_value";
    private static final String KEY_BUILD_TIME = "build_time_value";
    private static final String KEY_AUTO_START = "auto_start_enabled";
    private static final String KEY_ENABLE_LOG = "enable_log";
    private static final String KEY_ENABLE_AVC = "enable_avc_log_spoofing";
    private static final String KEY_HIDE_SUS_MOUNTS = "hide_sus_mounts_for_all_procs";
    private static final String KEY_ENABLE_HIDE_BL = "enable_hide_bl";
    private static final String KEY_CLEANUP_RESIDUE = "enable_cleanup_residue";
    private static final String KEY_UMOUNT_ZYGOTE = "umount_for_zygote_iso_service";
    private static final String KEY_SUS_PATHS = "sus_paths";
    private static final String KEY_SUS_LOOP_PATHS = "sus_loop_paths";
    private static final String KEY_SUS_MAPS = "sus_maps";
    private static final String KEY_KSTAT_CONFIGS = "kstat_configs";
    private static final String KEY_ADD_KSTAT_PATHS = "add_kstat_paths";
    private static final String KEY_ANDROID_DATA_PATH = "android_data_path";
    private static final String KEY_SDCARD_PATH = "sdcard_path";

    private static final String DEFAULT_UNAME = "default";
    private static final String DEFAULT_BUILD_TIME = "default";

    private static final String MODULE_ID = "susfs_manager";
    private static final String MODULE_PATH = "/data/adb/modules/" + MODULE_ID;

    private static final String KSUD_PATH = "/data/adb/ksu/bin/ksud";
    private static final String BINARY_DIR = "/data/adb/ksu/bin/";

    private static final String BINARY_NAME_SUKISU = "ksu_susfs";
    private static final String PATH_SUKISU = BINARY_DIR + BINARY_NAME_SUKISU;

    private static final String BINARY_NAME_NEXT = "susfsd";
    private static final String PATH_NEXT = BINARY_DIR + BINARY_NAME_NEXT;

    private static volatile SuSFSManager INSTANCE;
    private final SharedPreferences prefs;
    private final ExecutorService executor;
    private final Context context;
    private boolean isSupported = false;
    private String mSuSFSVersion = "";

    private String mWorkingBinaryPath = null;

    private SuSFSManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.executor = Executors.newSingleThreadExecutor();
        executor.submit(this::checkAndInitializeSupport);
    }

    public static SuSFSManager getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (SuSFSManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new SuSFSManager(context);
                }
            }
        }
        return INSTANCE;
    }

    private void checkAndInitializeSupport() {
        RootUtils root = RootUtils.getInstance();
        if (root.fileExists(PATH_SUKISU)) {
            String ver = root.executeCommand(PATH_SUKISU + " version");
            if (isValidVersion(ver)) {
                isSupported = true;
                mSuSFSVersion = ver.trim();
                mWorkingBinaryPath = PATH_SUKISU;
                Log.i(TAG, "Detected SuSFS via ksu_susfs: " + mSuSFSVersion);
                return;
            }
        }

        if (root.fileExists(PATH_NEXT)) {
            String ver = root.executeCommand(PATH_NEXT + " version");
            if (isValidVersion(ver)) {
                isSupported = true;
                mSuSFSVersion = ver.trim();
                mWorkingBinaryPath = PATH_NEXT;
                Log.i(TAG, "Detected SuSFS via susfsd: " + mSuSFSVersion);
                return;
            }
        }

        String ksudVersion = root.executeCommand(KSUD_PATH + " susfs version");
        if (isValidVersion(ksudVersion)) {
            isSupported = true;
            mSuSFSVersion = ksudVersion.trim();
            Log.i(TAG, "Detected SuSFS via ksud: " + mSuSFSVersion);
        }

        if (!isSupported) {
            String uname = root.executeCommand("uname -r").toLowerCase();
            if (uname.contains("susfs") || uname.contains("ksu")) {
                Log.i(TAG, "Detected SuSFS via kernel string, injecting tools...");
                installBinaryFromAssets();
                if (root.fileExists(PATH_SUKISU)) {
                     String ver = root.executeCommand(PATH_SUKISU + " version");
                     if (isValidVersion(ver)) {
                         isSupported = true;
                         mSuSFSVersion = ver.trim();
                         mWorkingBinaryPath = PATH_SUKISU;
                     }
                }
            }
        } else if (mWorkingBinaryPath == null) {
            installBinaryFromAssets();
            if (root.fileExists(PATH_SUKISU)) {
                mWorkingBinaryPath = PATH_SUKISU;
            }
        }
    }

    private boolean isValidVersion(String output) {
        return output != null && !output.isEmpty() && !output.contains("not found") && !output.contains("usage:");
    }

    public boolean isSusfsSupported() {
        return isSupported;
    }

    public String getSuSFSVersion() {
        return mSuSFSVersion;
    }

    private void installBinaryFromAssets() {
        RootUtils root = RootUtils.getInstance();

        root.executeCommand("mkdir -p " + BINARY_DIR);

        File cacheFile = new File(context.getCacheDir(), BINARY_NAME_SUKISU);
        try (InputStream in = context.getAssets().open(BINARY_NAME_SUKISU);
             FileOutputStream out = new FileOutputStream(cacheFile)) {

            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();

            root.executeCommand("cp " + cacheFile.getAbsolutePath() + " " + PATH_SUKISU);
            root.executeCommand("chmod 755 " + PATH_SUKISU);
            root.executeCommand("chown 0:0 " + PATH_SUKISU);

        } catch (IOException e) {
            Log.e(TAG, "Failed to extract SuSFS binary", e);
        } finally {
            if (cacheFile.exists()) cacheFile.delete();
        }
    }

    private String getSusfsBinPath() {
        if (mWorkingBinaryPath != null) return mWorkingBinaryPath;

        RootUtils root = RootUtils.getInstance();
        if (root.fileExists(PATH_SUKISU)) return PATH_SUKISU;
        if (root.fileExists(PATH_NEXT)) return PATH_NEXT;

        return null;
    }

    public boolean isAutoStartEnabled() { return prefs.getBoolean(KEY_AUTO_START, false); }
    public String getUname() { return prefs.getString(KEY_UNAME, DEFAULT_UNAME); }
    public String getBuildTime() { return prefs.getString(KEY_BUILD_TIME, DEFAULT_BUILD_TIME); }
    public boolean isLogEnabled() { return prefs.getBoolean(KEY_ENABLE_LOG, false); }
    public boolean isAvcSpoofingEnabled() { return prefs.getBoolean(KEY_ENABLE_AVC, false); }
    public boolean isHideSusMountsEnabled() { return prefs.getBoolean(KEY_HIDE_SUS_MOUNTS, true); }
    public boolean isHideBLEnabled() { return prefs.getBoolean(KEY_ENABLE_HIDE_BL, true); }
    public boolean isCleanupResidueEnabled() { return prefs.getBoolean(KEY_CLEANUP_RESIDUE, false); }
    public boolean isUmountZygoteEnabled() { return prefs.getBoolean(KEY_UMOUNT_ZYGOTE, false); }
    public String getAndroidDataPath() { return prefs.getString(KEY_ANDROID_DATA_PATH, "/sdcard/Android/data"); }
    public String getSdcardPath() { return prefs.getString(KEY_SDCARD_PATH, "/sdcard"); }

    public Set<String> getSusPaths() { return prefs.getStringSet(KEY_SUS_PATHS, new HashSet<>()); }
    public Set<String> getSusLoopPaths() { return prefs.getStringSet(KEY_SUS_LOOP_PATHS, new HashSet<>()); }
    public Set<String> getSusMaps() { return prefs.getStringSet(KEY_SUS_MAPS, new HashSet<>()); }
    public Set<String> getKstatConfigs() { return prefs.getStringSet(KEY_KSTAT_CONFIGS, new HashSet<>()); }
    public Set<String> getAddKstatPaths() { return prefs.getStringSet(KEY_ADD_KSTAT_PATHS, new HashSet<>()); }

    public void setAutoStartEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_START, enabled).apply();
        executor.submit(() -> {
            if (enabled) createMagiskModule(); else removeMagiskModule();
        });
    }

    public void setUname(String uname, String buildTime) {
        prefs.edit().putString(KEY_UNAME, uname).putString(KEY_BUILD_TIME, buildTime).apply();
        executeAndPersist("set_uname '" + uname + "' '" + buildTime + "'");
    }

    public void setEnableLog(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLE_LOG, enabled).apply();
        executeAndPersist("enable_log " + (enabled ? "1" : "0"));
    }

    public void setEnableAvcLogSpoofing(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLE_AVC, enabled).apply();
        executeAndPersist("enable_avc_log_spoofing " + (enabled ? "1" : "0"));
    }

    public void setHideSusMounts(boolean enabled) {
        prefs.edit().putBoolean(KEY_HIDE_SUS_MOUNTS, enabled).apply();
        executeAndPersist("hide_sus_mnts_for_all_procs " + (enabled ? "1" : "0"));
    }

    public void setUmountZygote(boolean enabled) {
        prefs.edit().putBoolean(KEY_UMOUNT_ZYGOTE, enabled).apply();
        executeAndPersist("umount_for_zygote_iso_service " + (enabled ? "1" : "0"));
    }

    public void setEnableHideBL(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLE_HIDE_BL, enabled).apply();
        if (isAutoStartEnabled()) executor.submit(this::createMagiskModule);
    }

    public void setCleanupResidue(boolean enabled) {
        prefs.edit().putBoolean(KEY_CLEANUP_RESIDUE, enabled).apply();
        if (isAutoStartEnabled()) executor.submit(this::createMagiskModule);
    }

    public void setAndroidDataPath(String path) {
        prefs.edit().putString(KEY_ANDROID_DATA_PATH, path).apply();
        executeAndPersist("set_android_data_root_path '" + path + "'");
    }

    public void setSdcardPath(String path) {
        prefs.edit().putString(KEY_SDCARD_PATH, path).apply();
        executeAndPersist("set_sdcard_root_path '" + path + "'");
    }

    public void addSusPath(String path) {
        addToSet(KEY_SUS_PATHS, path);
        executeAndPersist("add_sus_path '" + path + "'");
    }

    public void addSusLoopPath(String path) {
        addToSet(KEY_SUS_LOOP_PATHS, path);
        executeAndPersist("add_sus_path_loop '" + path + "'");
    }

    public void addSusMap(String path) {
        addToSet(KEY_SUS_MAPS, path);
        executeAndPersist("add_sus_map '" + path + "'");
    }

    public void addKstatPath(String path) {
        addToSet(KEY_ADD_KSTAT_PATHS, path);
        executeAndPersist("add_sus_kstat '" + path + "'");
    }

    public void addKstatConfig(String configLine) {
        addToSet(KEY_KSTAT_CONFIGS, configLine);
        if (isAutoStartEnabled()) executor.submit(this::createMagiskModule);
    }

    public void clearSet(String key) {
        prefs.edit().remove(key).apply();
        if (isAutoStartEnabled()) executor.submit(this::createMagiskModule);
    }

    private void addToSet(String key, String value) {
        Set<String> set = new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
        set.add(value);
        prefs.edit().putStringSet(key, set).apply();
    }

    private void executeAndPersist(String command) {
        executor.submit(() -> {
            String bin = getSusfsBinPath();
            if (bin != null) {
                RootUtils.getInstance().executeCommand(bin + " " + command);
            }
            if (isAutoStartEnabled()) createMagiskModule();
        });
    }

    private void createMagiskModule() {
        RootUtils root = RootUtils.getInstance();
        String binPath = getSusfsBinPath();

        if (binPath == null) return;

        root.executeCommand("mkdir -p " + MODULE_PATH);

        String moduleProp = "id=" + MODULE_ID + "\nname=SuSFS Manager Config\nversion=v2.0\nversionCode=2000\nauthor=FreeRunner\ndescription=Generated SuSFS Configuration\n";
        root.executeWriteCommand(MODULE_PATH + "/module.prop", moduleProp);

        StringBuilder script = new StringBuilder();
        script.append("#!/system/bin/sh\n");
        script.append("sleep 5\n");
        script.append("SUSFS_BIN=\"").append(binPath).append("\"\n");
        script.append("if [ ! -f \"$SUSFS_BIN\" ]; then exit 1; fi\n\n");

        script.append("\"$SUSFS_BIN\" set_android_data_root_path '").append(getAndroidDataPath()).append("'\n");
        script.append("\"$SUSFS_BIN\" set_sdcard_root_path '").append(getSdcardPath()).append("'\n");

        String uname = getUname();
        String time = getBuildTime();
        if (!DEFAULT_UNAME.equals(uname)) {
            script.append("\"$SUSFS_BIN\" set_uname '").append(uname).append("' '").append(time).append("'\n");
        }

        if (isLogEnabled()) script.append("\"$SUSFS_BIN\" enable_log 1\n");
        if (isAvcSpoofingEnabled()) script.append("\"$SUSFS_BIN\" enable_avc_log_spoofing 1\n");
        if (isHideSusMountsEnabled()) script.append("\"$SUSFS_BIN\" hide_sus_mnts_for_all_procs 1\n");
        if (isUmountZygoteEnabled()) script.append("\"$SUSFS_BIN\" umount_for_zygote_iso_service 1\n");

        appendSetToScript(script, KEY_SUS_PATHS, "add_sus_path");
        appendSetToScript(script, KEY_SUS_LOOP_PATHS, "add_sus_path_loop");
        appendSetToScript(script, KEY_SUS_MAPS, "add_sus_map");
        appendSetToScript(script, KEY_ADD_KSTAT_PATHS, "add_sus_kstat");

        for (String config : getKstatConfigs()) {
            String[] parts = config.split("\\|");
            if (parts.length >= 1) {
                script.append("\"$SUSFS_BIN\" add_sus_kstat_statically");
                for (String part : parts) {
                    script.append(" '").append(part.equals("default") ? "" : part).append("'");
                }
                script.append("\n");
                script.append("\"$SUSFS_BIN\" update_sus_kstat '").append(parts[0]).append("'\n");
            }
        }

        if (isHideBLEnabled()) {
             script.append("\n# Hide Bootloader Props\n");
             script.append("resetprop -n ro.boot.verifiedbootstate green\n");
             script.append("resetprop -n ro.boot.flash.locked 1\n");
             script.append("resetprop -n ro.boot.vbmeta.device_state locked\n");
             script.append("resetprop -n ro.secure 1\n");
             script.append("resetprop -n ro.debuggable 0\n");
        }

        if (isCleanupResidueEnabled()) {
             script.append("\n# Cleanup Residue\n");
             script.append("rm -rf /data/local/tmp/.*\n");
        }

        root.executeWriteCommand(MODULE_PATH + "/service.sh", script.toString());
        root.executeCommand("chmod 755 " + MODULE_PATH + "/service.sh");
        root.executeCommand("rm -f " + MODULE_PATH + "/disable");
    }

    private void appendSetToScript(StringBuilder script, String key, String command) {
        for (String val : prefs.getStringSet(key, new HashSet<>())) {
            script.append("\"$SUSFS_BIN\" ").append(command).append(" '").append(val).append("'\n");
        }
    }

    private void removeMagiskModule() {
        RootUtils.getInstance().executeCommand("rm -rf " + MODULE_PATH);
    }
}
