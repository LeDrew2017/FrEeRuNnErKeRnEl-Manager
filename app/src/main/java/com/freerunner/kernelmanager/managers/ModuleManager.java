package com.freerunner.kernelmanager.managers;

import android.util.Log;
import com.freerunner.kernelmanager.utils.KsuCli;
import com.topjohnwu.superuser.io.SuFile;
import com.topjohnwu.superuser.io.SuFileInputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

public class ModuleManager {
    private static final String TAG = "ModuleManager";
    private static final String MODULE_DIR = "/data/adb/modules";
    private static final String MODULE_UPDATE_DIR = "/data/adb/modules_update";

    private static ModuleManager instance;

    public static synchronized ModuleManager getInstance() {
        if (instance == null) {
            instance = new ModuleManager();
        }
        return instance;
    }

    public List<ModuleInfo> getModules() {
        List<ModuleInfo> modules = new ArrayList<>();
        SuFile dir = new SuFile(MODULE_DIR);
        if (!dir.exists() || !dir.isDirectory()) {
            return modules;
        }

        SuFile[] files = dir.listFiles();
        if (files == null) return modules;

        for (SuFile file : files) {
            if (file.isDirectory()) {
                ModuleInfo module = parseModule(file.getName());
                if (module != null) {
                    modules.add(module);
                }
            }
        }
        
        Collections.sort(modules, (m1, m2) -> m1.name.compareToIgnoreCase(m2.name));
        return modules;
    }

    private ModuleInfo parseModule(String id) {
        SuFile updateFile = new SuFile(MODULE_UPDATE_DIR, id);
        SuFile targetDir = updateFile.exists() ? updateFile : new SuFile(MODULE_DIR, id);
        SuFile propFile = new SuFile(targetDir, "module.prop");

        if (!propFile.exists()) return null;

        ModuleInfo info = new ModuleInfo();
        info.id = id;
        info.path = new SuFile(MODULE_DIR, id).getAbsolutePath(); 
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new SuFileInputStream(propFile)))) {
            Properties props = new Properties();
            props.load(reader);
            
            info.name = props.getProperty("name", id);
            info.version = props.getProperty("version", "");
            info.versionCode = props.getProperty("versionCode", "");
            info.author = props.getProperty("author", "");
            info.description = props.getProperty("description", "");
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse module: " + id, e);
            return null;
        }

        SuFile installedDir = new SuFile(MODULE_DIR, id);
        SuFile disableFile = new SuFile(installedDir, "disable");
        SuFile removeFile = new SuFile(installedDir, "remove");

        info.enabled = !disableFile.exists();
        info.toBeRemoved = removeFile.exists();
        info.toBeUpdated = updateFile.exists();
        info.webUiUrl = getWebUiUrl(installedDir);

        return info;
    }
    
    private String getWebUiUrl(SuFile moduleDir) {
        SuFile webRoot = new SuFile(moduleDir, "webroot/index.html");
        if (webRoot.exists()) {
            return webRoot.getAbsolutePath();
        }
        return null;
    }

    public boolean toggleModule(String moduleId, boolean enable) {
        if (enable) {
            return KsuCli.enableModule(moduleId);
        } else {
            return KsuCli.disableModule(moduleId);
        }
    }

    public boolean markForRemoval(String moduleId, boolean remove) {
        SuFile moduleDir = new SuFile(MODULE_DIR, moduleId);
        SuFile removeFile = new SuFile(moduleDir, "remove");
        
        if (remove) {
            return removeFile.createNewFile();
        } else {
            return removeFile.delete();
        }
    }

    public boolean installModule(String zipPath) {
        return KsuCli.installModule(zipPath);
    }

    public static class ModuleInfo {
        public String id;
        public String name;
        public String version;
        public String versionCode;
        public String author;
        public String description;
        public String path;
        public String webUiUrl;
        
        public boolean enabled;
        public boolean toBeRemoved;
        public boolean toBeUpdated;
    }
}
