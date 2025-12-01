package com.freerunner.kernelmanager.utils;

import android.content.Context;
import android.system.Os;
import com.freerunner.kernelmanager.utils.RootUtils;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KsuSystem {

    private static final String TAG = "KsuSystem";
    private static final String SYSTEM_KSUD_PATH = "/data/adb/ksu/bin/ksud";
    private static final String BUSYBOX = "/data/adb/ksu/bin/busybox";
    private static String cachedSuSfsPath = null;

    private static String getKsuDaemonPath(Context context) {
        File libDir = new File(context.getApplicationInfo().nativeLibraryDir);

        if (isUsingOverlayFS()) {
            File overlay = new File(libDir, "libksud_overlayfs.so");
            if (overlay.exists()) return overlay.getAbsolutePath();
        }

        File magic = new File(libDir, "libksud_magic.so");
        if (magic.exists()) return magic.getAbsolutePath();

        File standard = new File(libDir, "libksud.so");
        if (standard.exists()) return standard.getAbsolutePath();

        return SYSTEM_KSUD_PATH;
    }

    public static String getSuSFSBinary(Context context) {
        if (cachedSuSfsPath != null) {
            return cachedSuSfsPath;
        }

        if (context != null) {
            File lib = new File(context.getApplicationInfo().nativeLibraryDir, "libksu_susfs.so");
            if (lib.exists()) {
                cachedSuSfsPath = lib.getAbsolutePath();
                return cachedSuSfsPath;
            }
        }

        String[] candidates = {
            "ksu_susfs",
            "susfsd",
            "/data/adb/ksu/bin/ksu_susfs",
            "/data/adb/ksu/bin/susfsd",
            "/data/adb/modules/susfs/system/bin/susfsd"
        };

        RootUtils root = RootUtils.getInstance();

        for (String binary : candidates) {
            if (binary.startsWith("/")) {
                if (root.fileExists(binary)) {
                    cachedSuSfsPath = binary;
                    return binary;
                }
            } else {
                String path = root.executeCommand("which " + binary);
                if (!path.isEmpty()) {
                    cachedSuSfsPath = binary;
                    return binary;
                }
            }
        }
        return null;
    }

    public static boolean isSusfsSupported(Context context) {
        String bin = getSuSFSBinary(context);
        if (bin == null) return false;

        String result = RootUtils.getInstance().executeCommand(bin + " support");
        return result.contains("true") || result.contains("1");
    }

    public static String getSusfsVersion(Context context) {
        String bin = getSuSFSBinary(context);
        if (bin == null) return "Unknown";
        return RootUtils.getInstance().executeCommand(bin + " show version");
    }

    public static String getSusfsVariant(Context context) {
        String bin = getSuSFSBinary(context);
        if (bin == null) return "Unknown";
        return RootUtils.getInstance().executeCommand(bin + " show variant");
    }

    public static String getSusfsFeatures(Context context) {
        String bin = getSuSFSBinary(context);
        if (bin == null) return "";
        return RootUtils.getInstance().executeCommand(bin + " show enabled_features");
    }

    public static void enableSusfsMode(Context context, int mode) {
        if (!RootUtils.getInstance().executeCommand("which sus_su").isEmpty()) {
            RootUtils.getInstance().executeCommand("sus_su " + mode);
            return;
        }

        String bin = getSuSFSBinary(context);
        if (bin != null) {
            RootUtils.getInstance().executeCommand(bin + " sus_su " + mode);
        }
    }

    public static String getInstallBootCommand(Context context, String bootPath, String lkmPath, String kmi, boolean ota, String outputDir) {
        File magiskBoot = new File(context.getApplicationInfo().nativeLibraryDir, "libmagiskboot.so");
        String ksud = getKsuDaemonPath(context);

        StringBuilder cmd = new StringBuilder();
        cmd.append(ksud).append(" boot-patch --magiskboot ").append(magiskBoot.getAbsolutePath());

        if (bootPath != null) {
            cmd.append(" -b ").append(bootPath);
        } else {
            cmd.append(" -f");
        }

        if (ota) {
            cmd.append(" -u");
        }

        if (lkmPath != null) {
            cmd.append(" -m ").append(lkmPath);
        } else if (kmi != null) {
            cmd.append(" --kmi ").append(kmi);
        }

        if (outputDir != null) {
            cmd.append(" -o ").append(outputDir);
        }

        return cmd.toString();
    }

    public static String getCurrentKmi(Context context) {
        String ksud = getKsuDaemonPath(context);
        return RootUtils.getInstance().executeCommand(ksud + " boot-info current-kmi").trim();
    }

    public static List<String> getSupportedKmis(Context context) {
        String ksud = getKsuDaemonPath(context);
        String result = RootUtils.getInstance().executeCommand(ksud + " boot-info supported-kmi");
        if (result == null || result.isEmpty()) return new ArrayList<>();

        String[] lines = result.split("\n");
        List<String> kmis = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kmis.add(line.trim());
            }
        }
        return kmis;
    }

    public static boolean isUsingOverlayFS() {
        String result = RootUtils.getInstance().executeCommand("cat /data/adb/ksu/mount_system");
        return result != null && result.trim().equals("OVERLAYFS");
    }

    public static void setMountSystem(boolean useOverlayFs) {
        String value = useOverlayFs ? "OVERLAYFS" : "MAGIC_MOUNT";
        RootUtils.getInstance().executeCommand("echo -n " + value + " > /data/adb/ksu/mount_system");
    }

    public static boolean backupModules() {
        if (!RootUtils.getInstance().fileExists("/data/adb/modules")) return false;

        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String baseBackupDir = "/data/adb/ksu/backup/modules";
        String backupDir = baseBackupDir + "/" + timestamp;

        RootUtils.getInstance().executeCommand("mkdir -p " + backupDir);

        String tarName = "modules_backup_" + timestamp + ".tar";
        String tarPath = "/data/local/tmp/" + tarName;
        String finalPath = baseBackupDir + "/" + tarName;

        String tarCmd = BUSYBOX + " tar -cpf " + tarPath + " -C /data/adb/modules .";
        RootUtils.getInstance().executeCommand(tarCmd);

        RootUtils.getInstance().executeCommand("cp " + tarPath + " " + finalPath);
        RootUtils.getInstance().executeCommand("rm " + tarPath);

        return RootUtils.getInstance().fileExists(finalPath);
    }

    public static boolean restoreModules() {
        String findCmd = "ls -t /data/adb/ksu/backup/modules/modules_backup_*.tar 2>/dev/null | head -n 1";
        String tarPath = RootUtils.getInstance().executeCommand(findCmd).trim();

        if (tarPath.isEmpty()) return false;

        String extractCmd = BUSYBOX + " tar -xpf " + tarPath + " -C /data/adb/modules_update";
        RootUtils.getInstance().executeCommand("mkdir -p /data/adb/modules_update");
        RootUtils.getInstance().executeCommand(extractCmd);

        return true;
    }

    public static boolean isGki() {
        try {
            String release = Os.uname().release;
            Matcher matcher = Pattern.compile("^(\\d+)\\.(\\d+)").matcher(release);

            if (matcher.find()) {
                int major = Integer.parseInt(matcher.group(1));
                int minor = Integer.parseInt(matcher.group(2));

                if (major > 5) return true;
                if (major == 5 && minor >= 10) return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }
}
