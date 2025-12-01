package com.freerunner.kernelmanager.utils;

import android.content.Context;
import android.content.pm.PackageManager;
import com.freerunner.kernelmanager.models.ProfileCapabilities;
import com.freerunner.kernelmanager.models.ProfileGroups;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class KsuProfileManager {

    private static final String TAG = "KsuProfileManager";
    private static final String PATH_STANDARD = "/data/adb/ksu/bin/ksud";
    private static final String PATH_LEGACY = "/data/adb/ksud";
    private static String cachedBinaryPath = null;
    private static final String NON_ROOT_DEFAULT_PROFILE_KEY = "$";
    private static final int NOBODY_UID = 9999;

    public static final int NAMESPACE_INHERITED = 0;
    public static final int NAMESPACE_GLOBAL = 1;
    public static final int NAMESPACE_INDIVIDUAL = 2;

    private static String getBinaryPath() {
        if (cachedBinaryPath != null) return cachedBinaryPath;
        if (RootUtils.getInstance().fileExists(PATH_STANDARD)) cachedBinaryPath = PATH_STANDARD;
        else if (RootUtils.getInstance().fileExists(PATH_LEGACY)) cachedBinaryPath = PATH_LEGACY;
        else cachedBinaryPath = PATH_STANDARD;
        return cachedBinaryPath;
    }

    public static synchronized boolean grantRoot(String packageName, int realUid) {
        Natives.Profile profile = Natives.getAppProfile(packageName, realUid);
        if (profile == null) {
            profile = new Natives.Profile(packageName);
            profile.currentUid = realUid;
        }
        profile.allowSu = true;
        boolean success = Natives.setAppProfile(profile);
        if (success) forceStopPackage(packageName);
        return success;
    }

    public static synchronized boolean revokeRoot(Context context, String packageName) {
        int realUid = getUid(context, packageName);
        Natives.Profile profile = Natives.getAppProfile(packageName, realUid);
        if (profile == null) {
            profile = new Natives.Profile(packageName);
            profile.currentUid = realUid;
        }
        profile.allowSu = false;
        boolean success = Natives.setAppProfile(profile);
        if (success) forceStopPackage(packageName);
        return success;
    }

    public static synchronized boolean restoreDefaultProfile(String packageName, int realUid) {
        Natives.Profile profile = Natives.getAppProfile(packageName, realUid);
        if (profile == null) {
            profile = new Natives.Profile(packageName);
            profile.currentUid = realUid;
        }
        profile.allowSu = true;
        profile.rootUseDefault = true;
        profile.rootTemplate = "";
        profile.uid = Natives.ROOT_UID;
        profile.gid = Natives.ROOT_GID;
        profile.groups.clear();
        profile.capabilities.clear();
        profile.context = Natives.KERNEL_SU_DOMAIN;
        profile.namespace = NAMESPACE_INHERITED;
        boolean success = Natives.setAppProfile(profile);
        if (success) {
            applySepolicy(packageName, "");
            forceStopPackage(packageName);
        }
        return success;
    }

    public static synchronized boolean grantCustomRoot(String packageName, int targetUid, int targetGid,
                                                       List<ProfileGroups> groups, List<ProfileCapabilities> caps, int realUid,
                                                       String rules, String context, int namespace, String templateId) {

        if (!validateProfileInput(packageName, targetUid, targetGid)) {
            return false;
        }

        Natives.Profile profile = Natives.getAppProfile(packageName, realUid);
        if (profile == null) {
            profile = new Natives.Profile(packageName);
            profile.currentUid = realUid;
        }

        profile.allowSu = true;
        profile.rootUseDefault = false;
        profile.rootTemplate = (templateId != null) ? templateId : "";
        profile.uid = targetUid;
        profile.gid = targetGid;
        profile.namespace = namespace;

        profile.groups.clear();
        if (groups != null) {
            int limit = Math.min(groups.size(), 32);
            for (int i = 0; i < limit; i++) {
                profile.groups.add(groups.get(i).getGid());
            }
        }

        profile.capabilities.clear();
        if (caps != null) {
            for (ProfileCapabilities cap : caps) {
                profile.capabilities.add(cap.getCap());
            }
        }

        profile.context = (context != null && !context.isEmpty()) ? context : Natives.KERNEL_SU_DOMAIN;

        boolean success = Natives.setAppProfile(profile);

        if (success) {
            if (rules != null && !rules.isEmpty()) {
                applySepolicy(packageName, rules);
            }
            forceStopPackage(packageName);
        }

        return success;
    }

    private static boolean validateProfileInput(String pkg, int uid, int gid) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (uid < 0 || gid < 0) return false;
        return true;
    }

    public static synchronized boolean setUmountModules(Context context, String packageName, boolean enable) {
        int realUid = getUid(context, packageName);
        Natives.Profile profile = Natives.getAppProfile(packageName, realUid);
        if (profile == null) {
            profile = new Natives.Profile(packageName);
            profile.currentUid = realUid;
        }
        profile.umountModules = enable;
        profile.nonRootUseDefault = false;
        boolean success = Natives.setAppProfile(profile);
        if (success) forceStopPackage(packageName);
        return success;
    }

    public static synchronized boolean setGlobalDefaultUmount(boolean enable) {
        Natives.Profile globalProfile = new Natives.Profile(NON_ROOT_DEFAULT_PROFILE_KEY);
        globalProfile.currentUid = NOBODY_UID;
        globalProfile.allowSu = false;
        globalProfile.umountModules = enable;
        return Natives.setAppProfile(globalProfile);
    }

    public static boolean getGlobalDefaultUmount() {
        Natives.Profile profile = Natives.getAppProfile(NON_ROOT_DEFAULT_PROFILE_KEY, NOBODY_UID);
        return profile != null ? profile.umountModules : true;
    }

    private static void applySepolicy(String packageName, String rules) {
        String ksud = getBinaryPath();
        String safeRules = rules.replace("'", "'\\''");
        String cmd = ksud + " profile set-sepolicy " + packageName + " '" + safeRules + "'";
        RootUtils.getInstance().executeCommand(cmd);
    }

    public static JSONObject getProfile(Context context, String packageName) {
        int uid = getUid(context, packageName);
        if (uid == -1) return null;
        Natives.Profile p = Natives.getAppProfile(packageName, uid);
        if (p == null) return null;
        try {
            JSONObject json = new JSONObject();
            json.put("name", p.name);
            json.put("uid", p.uid);
            json.put("gid", p.gid);
            json.put("allowSu", p.allowSu);
            json.put("rootUseDefault", p.rootUseDefault);
            json.put("nonRootUseDefault", p.nonRootUseDefault);
            json.put("umountModules", p.umountModules);
            json.put("context", p.context);
            json.put("namespace", p.namespace);
            JSONArray groups = new JSONArray();
            for(int g : p.groups) groups.put(g);
            json.put("groups", groups);
            JSONArray caps = new JSONArray();
            for(int c : p.capabilities) caps.put(c);
            json.put("capabilities", caps);
            return json;
        } catch (JSONException e) { return null; }
    }

    public static Set<String> getRootedPackages(PackageManager pm) {
        Set<String> rootedPackages = new HashSet<>();
        int[] uids = Natives.getAllowList();
        if (uids == null) return rootedPackages;
        for (int uid : uids) {
            String[] pkgs = pm.getPackagesForUid(uid);
            if (pkgs != null) Collections.addAll(rootedPackages, pkgs);
        }
        return rootedPackages;
    }

    public static boolean isAppRooted(Context context, String packageName) {
        int uid = getUid(context, packageName);
        if (uid == -1) return false;
        Natives.Profile p = Natives.getAppProfile(packageName, uid);
        return p != null && p.allowSu;
    }

    public static boolean isUmountModulesEnabled(Context context, String packageName) {
        int uid = getUid(context, packageName);
        if (uid == -1) return getGlobalDefaultUmount();
        Natives.Profile p = Natives.getAppProfile(packageName, uid);
        if (p == null) return getGlobalDefaultUmount();
        if (p.nonRootUseDefault) return getGlobalDefaultUmount();
        return p.umountModules;
    }

    private static void forceStopPackage(String packageName) {
        if (!packageName.equals(NON_ROOT_DEFAULT_PROFILE_KEY)) {
            RootUtils.getInstance().executeCommand("am force-stop " + packageName);
        }
    }

    private static int getUid(Context context, String packageName) {
        try { return context.getPackageManager().getApplicationInfo(packageName, 0).uid; }
        catch (PackageManager.NameNotFoundException e) { return -1; }
    }
}
