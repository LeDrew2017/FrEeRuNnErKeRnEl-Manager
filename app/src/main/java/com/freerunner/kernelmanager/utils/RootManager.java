package com.freerunner.kernelmanager.utils;

import android.app.Application;
import com.freerunner.kernelmanager.BuildConfig;
import com.topjohnwu.superuser.Shell;
import java.io.File;
import timber.log.Timber;

public class RootManager {

    private static final String TAG = "RootManager";

    public static volatile boolean isRooted = false;
    public static boolean isMagisk = false;
    public static boolean isKernelSU = false;

    private static final String KERNELSU_SU_PATH = "/data/adb/ksu/bin/su";

    public static void init(Application application) {
        detectRootProvider();
        configureShell();
        Shell.getShell(shell -> {
            isRooted = shell.isRoot();
        });
    }

    private static void detectRootProvider() {
        isMagisk = new File("/sbin/.magisk").exists() ||
                   new File("/data/adb/magisk").exists() ||
                   new File("/sbin/magisk").exists();

        isKernelSU = new File("/proc/ksu").exists() ||
                     new File("/dev/ksu").exists() ||
                     new File(KERNELSU_SU_PATH).exists();
    }

    private static void configureShell() {
        int flags = Shell.FLAG_REDIRECT_STDERR | Shell.FLAG_MOUNT_MASTER;

        Shell.enableVerboseLogging = BuildConfig.DEBUG;
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(flags)
                .setTimeout(20)
        );
    }

    public static boolean hasRoot() {
        return isRooted;
    }
}
