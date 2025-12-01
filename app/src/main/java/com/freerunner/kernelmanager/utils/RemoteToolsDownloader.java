package com.freerunner.kernelmanager.utils;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class RemoteToolsDownloader {
    private static final String TAG = "RemoteToolsDownloader";
    private static final String KPTOOLS_URL = "https://raw.githubusercontent.com/ShirkNeko/SukiSU_patch/refs/heads/main/kpm/kptools";
    private static final String KPIMG_URL = "https://raw.githubusercontent.com/ShirkNeko/SukiSU_patch/refs/heads/main/kpm/kpimg";

    private final Context context;
    private final File workDir;

    public RemoteToolsDownloader(Context context) {
        this.context = context;
        this.workDir = new File(context.getFilesDir(), "kpm_tools");
        if (!this.workDir.exists()) this.workDir.mkdirs();
    }

    public boolean prepareTools() {
        boolean kptools = downloadFile("kptools", KPTOOLS_URL);
        boolean kpimg = downloadFile("kpimg", KPIMG_URL);
        
        if (kptools && kpimg) {
            // Set executable permission
            File tool = new File(workDir, "kptools");
            tool.setExecutable(true);
            RootUtils.getInstance().executeCommand("chmod 755 " + tool.getAbsolutePath());
            return true;
        }
        return false;
    }

    public String getToolsDir() {
        return workDir.getAbsolutePath();
    }

    private boolean downloadFile(String name, String urlString) {
        File target = new File(workDir, name);
        if (target.exists() && target.length() > 0) return true;

        try {
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.connect();

            if (conn.getResponseCode() == 200) {
                try (InputStream is = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(target)) {
                    byte[] buffer = new byte[4096];
                    int len;
                    while ((len = is.read(buffer)) > 0) {
                        fos.write(buffer, 0, len);
                    }
                    return true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to download " + name, e);
        }
        return false;
    }
}
