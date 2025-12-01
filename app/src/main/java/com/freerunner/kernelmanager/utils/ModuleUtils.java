package com.freerunner.kernelmanager.utils;

import com.freerunner.kernelmanager.models.Module;
import java.util.ArrayList;
import java.util.List;

import timber.log.Timber;

public class ModuleUtils {

    private static final String MODULES_PATH = "/data/adb/modules";

    public static List<Module> getAllModules() {
        List<Module> modules = new ArrayList<>();
        RootUtils root = RootUtils.getInstance();

        String lsOutput = root.executeCommand("ls " + MODULES_PATH);
        if (lsOutput.isEmpty()) return modules;

        String[] folders = lsOutput.split("\n");
        for (String folderId : folders) {
            folderId = folderId.trim();
            if (folderId.isEmpty()) continue;

            String modulePath = MODULES_PATH + "/" + folderId;
            if (!root.fileExists(modulePath + "/module.prop")) continue;

            String propContent = root.readFromFile(modulePath + "/module.prop");
            String name = parseProp(propContent, "name");
            String version = parseProp(propContent, "version");
            String author = parseProp(propContent, "author");
            String description = parseProp(propContent, "description");
            boolean enabled = !root.fileExists(modulePath + "/disable");

            Module module = new Module(folderId, name, version, author, description, enabled);

            if (root.fileExists(modulePath + "/webroot/index.html")) {
                module.setHasWebUI(true);
            }
            if (root.fileExists(modulePath + "/action.sh")) {
                module.setHasActionScript(true);
            }

            modules.add(module);
        }
        return modules;
    }

    public static void toggleModule(String moduleId, boolean enable) {
        String disablePath = MODULES_PATH + "/" + moduleId + "/disable";
        if (enable) {
            RootUtils.getInstance().executeCommand("rm -f " + disablePath);
        } else {
            RootUtils.getInstance().executeCommand("touch " + disablePath);
        }
    }

    public static void uninstallModule(String moduleId) {
        String removePath = MODULES_PATH + "/" + moduleId + "/remove";
        RootUtils.getInstance().executeCommand("touch " + removePath);
    }

    private static String parseProp(String content, String key) {
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.startsWith(key + "=")) {
                return line.substring(key.length() + 1).trim();
            }
        }
        return "";
    }
}
