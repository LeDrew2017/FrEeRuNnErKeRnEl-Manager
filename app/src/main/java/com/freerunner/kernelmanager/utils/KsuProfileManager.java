package com.freerunner.kernelmanager.utils;

import com.freerunner.kernelmanager.models.RootTemplate;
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
}
