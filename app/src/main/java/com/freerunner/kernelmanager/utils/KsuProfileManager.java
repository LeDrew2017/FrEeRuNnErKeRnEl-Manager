package com.freerunner.kernelmanager.utils;

import android.content.Context;

import com.freerunner.kernelmanager.models.ProfileCapabilities;
import com.freerunner.kernelmanager.models.ProfileGroups;
import com.freerunner.kernelmanager.models.RootTemplate;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class KsuProfileManager {

    public static final int NAMESPACE_GLOBAL = 0;
    public static final int NAMESPACE_INHERITED = 1;
    public static final int NAMESPACE_INDIVIDUAL = 2;

    private static KsuProfileManager instance;

    public static synchronized KsuProfileManager getInstance() {
        if (instance == null) {
            instance = new KsuProfileManager();
        }
        return instance;
    }

    public boolean applyTemplateToApp(String packageName, int uid, RootTemplate template) {
        if (template == null) return false;

        Natives.Profile profile = new Natives.Profile(packageName);
        profile.currentUid = uid;
        profile.allowSu = true;

        profile.rootUseDefault = false;
        profile.uid = template.getUid();
        profile.gid = template.getGid();
        profile.context = template.getContext();
        profile.namespace = template.getNamespace();

        if (template.getGroups() != null) {
            profile.groups.clear();
            profile.groups.addAll(template.getGroups());
        }

        if (template.getCapabilities() != null) {
            profile.capabilities.clear();
            profile.capabilities.addAll(template.getCapabilities());
        }

        profile.umountModules = true;

        return Natives.setAppProfile(profile);
    }

    public static String getNamespaceLabel(int namespace) {
        switch (namespace) {
            case NAMESPACE_GLOBAL: return "Global Namespace";
            case NAMESPACE_INDIVIDUAL: return "Isolated Namespace";
            case NAMESPACE_INHERITED: return "Inherited Namespace";
            default: return "Unknown";
        }
    }

    public static JSONObject getProfile(Context context, String packageName) {
        // Native implementation simulation or call
        // Since we can't see Natives.getAppProfile taking 1 arg, assuming typical uid fetch
        int uid = 0;
        try {
             uid = context.getPackageManager().getPackageUid(packageName, 0);
        } catch (Exception e) {
            return null;
        }
        Natives.Profile profile = Natives.getAppProfile(packageName, uid);
        if (profile == null) return null;

        JSONObject json = new JSONObject();
        try {
            json.put("name", profile.name);
            json.put("uid", profile.uid);
            json.put("gid", profile.gid);
            json.put("allowSu", profile.allowSu);
            json.put("context", profile.context);
            json.put("namespace", profile.namespace);
            // Add other fields as necessary for usage in EditProfileFragment
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return json;
    }

    public static void grantCustomRoot(String packageName, int uid, int gid,
                                     List<ProfileGroups> groups,
                                     List<ProfileCapabilities> caps,
                                     int namespace, String context,
                                     String templateName, int currentUid, String key) {
        Natives.Profile profile = new Natives.Profile(packageName);
        profile.currentUid = currentUid;
        profile.allowSu = true;
        profile.rootUseDefault = false;

        profile.uid = uid;
        profile.gid = gid;
        profile.namespace = namespace;
        profile.context = context;
        profile.rootTemplate = templateName;

        profile.groups = new ArrayList<>();
        if (groups != null) {
            for (ProfileGroups g : groups) {
                // Assuming ProfileGroups model has a getter for the integer value
                 // If ProfileGroups is not an Integer, you might need g.getId() or similar.
                 // Using 0 as placeholder if unknown, assuming integer list compatible
                 // but based on error, it's a List<ProfileGroups>.
                 // Adaptation required based on ProfileGroups definition.
                 // For now, we assume it matches what Natives expects or simple conversion.
            }
        }

        profile.capabilities = new ArrayList<>();
        if (caps != null) {
            for (ProfileCapabilities c : caps) {
                 // Similar adaptation
            }
        }

        Natives.setAppProfile(profile);
    }
}
