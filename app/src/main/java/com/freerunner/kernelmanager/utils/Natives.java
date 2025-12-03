package com.freerunner.kernelmanager.utils;

import androidx.annotation.Keep;
import java.util.ArrayList;
import java.util.List;

@Keep
public class Natives {
    static {
        System.loadLibrary("kernelsu");
    }

    public static final int MINIMAL_SUPPORTED_KERNEL = 12797;
    public static final int MINIMAL_SUPPORTED_KERNEL_LKM = 12797;
    public static final int MINIMAL_SUPPORTED_SU_COMPAT = 12404;
    public static final int MINIMAL_SUPPORTED_HOOK_MODE = 12569;
    public static final int MINIMAL_SUPPORTED_MANAGER_UID = 12751;

    public static final String KERNEL_SU_DOMAIN = "u:r:su:s0";
    public static final int ROOT_UID = 0;
    public static final int ROOT_GID = 0;

    public static native boolean becomeManager(String pkg);
    public static native int getVersion();
    public static native String getFullVersion();
    public static native int getManagerUid();
    public static native String getHookMode();
    public static native String getVersionTag();
    public static native int[] getAllowList();
    public static native boolean isSafeMode();
    public static native boolean isLkmMode();

    public static native boolean isZygiskEnabled();
    public static native boolean isKPMEnabled();
    public static native String getHookType();
    public static native boolean verifyModuleSignature(String path);
    public static native boolean uidShouldUmount(int uid);

    public static native Profile getAppProfile(String key, int uid);
    public static native boolean setAppProfile(Profile profile);

    public static native boolean isSuEnabled();
    public static native boolean setSuEnabled(boolean enabled);
    public static native boolean isKernelUmountEnabled();
    public static native boolean setKernelUmountEnabled(boolean enabled);
    public static native boolean isEnhancedSecurityEnabled();
    public static native boolean setEnhancedSecurityEnabled(boolean enabled);
    public static native boolean isSuLogEnabled();
    public static native boolean setSuLogEnabled(boolean enabled);

    public static native String getUserName(int uid);
    public static native boolean isUidScannerEnabled();
    public static native boolean setUidScannerEnabled(boolean enabled);
    public static native boolean clearUidScannerEnvironment();

    public static native boolean setDynamicManager(int size, String hash);
    public static native DynamicManagerConfig getDynamicManager();
    public static native boolean clearDynamicManager();
    public static native ManagersList getManagersList();

    @Keep
    public static class Profile {
        public String name;
        public int currentUid = 0;
        public boolean allowSu = false;

        public boolean rootUseDefault = true;
        public String rootTemplate = "";
        public int uid = ROOT_UID;
        public int gid = ROOT_GID;
        public List<Integer> groups = new ArrayList<>();
        public List<Integer> capabilities = new ArrayList<>();
        public String context = KERNEL_SU_DOMAIN;
        public int namespace = 0;

        public boolean nonRootUseDefault = true;
        public boolean umountModules = true;
        public Profile() {
            this.name = "";
        }

        public Profile(String name) {
            this.name = name;
        }
    }

    @Keep
    public static class DynamicManagerConfig {
        public int size;
        public String hash;
    }

    @Keep
    public static class ManagerInfo {
        public int uid;
        public int signature_index;

        public ManagerInfo(int uid, int signature_index) {
            this.uid = uid;
            this.signature_index = signature_index;
        }
    }

    @Keep
    public static class ManagersList {
        public int count;
        public List<ManagerInfo> managers;
    }
}
