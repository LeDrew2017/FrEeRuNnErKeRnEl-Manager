package com.freerunner.kernelmanager.utils;

import android.util.Log;
import com.topjohnwu.superuser.Shell;
import java.util.List;

public class KsuCli {
    private static final String TAG = "KsuCli";
    private static final String KSUD_PATH = "/data/adb/ksu/bin/ksud";

    public static boolean isKsudAvailable() {
        return Shell.cmd(KSUD_PATH + " -V").exec().isSuccess();
    }

    public static String getVersion() {
        List<String> result = Shell.cmd(KSUD_PATH + " -V").exec().getOut();
        return result.isEmpty() ? "Unknown" : result.get(0);
    }

    public static boolean installModule(String path) {
        Shell.Result result = Shell.cmd(KSUD_PATH + " module install \"" + path + "\"").exec();
        if (!result.isSuccess()) {
            Log.e(TAG, "Failed to install module: " + result.getErr());
        }
        return result.isSuccess();
    }

    public static boolean uninstallModule(String moduleId) {
        return Shell.cmd(KSUD_PATH + " module uninstall " + moduleId).exec().isSuccess();
    }

    public static boolean enableModule(String moduleId) {
        return Shell.cmd(KSUD_PATH + " module enable " + moduleId).exec().isSuccess();
    }

    public static boolean disableModule(String moduleId) {
        return Shell.cmd(KSUD_PATH + " module disable " + moduleId).exec().isSuccess();
    }

    public static void restorecon(String path) {
        Shell.cmd(KSUD_PATH + " restorecon " + path).exec();
    }

    public static boolean mount(String source, String target) {
        return Shell.cmd(KSUD_PATH + " mount " + source + " " + target).exec().isSuccess();
    }

    public static boolean umount(String target) {
        return Shell.cmd(KSUD_PATH + " umount " + target).exec().isSuccess();
    }
    
    public static boolean allowUid(int uid) {
        return Shell.cmd(KSUD_PATH + " profile allow " + uid).exec().isSuccess();
    }

    public static boolean denyUid(int uid) {
        return Shell.cmd(KSUD_PATH + " profile deny " + uid).exec().isSuccess();
    }
    
    public static boolean setSusfsSpoof(boolean enable) {
        String cmd = enable ? "enable-spoof" : "disable-spoof";
        return Shell.cmd(KSUD_PATH + " susfs " + cmd).exec().isSuccess();
    }
}
