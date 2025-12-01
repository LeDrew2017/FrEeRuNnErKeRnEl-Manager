package com.freerunner.kernelmanager.web;

import android.content.Context;
import android.util.Log;
import android.webkit.WebResourceResponse;
import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;
import androidx.webkit.WebViewAssetLoader;
import com.topjohnwu.superuser.Shell;
import com.topjohnwu.superuser.io.SuFile;
import com.topjohnwu.superuser.io.SuFileInputStream;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.zip.GZIPInputStream;

public final class SuFilePathHandler implements WebViewAssetLoader.PathHandler {
    private static final String TAG = "SuFilePathHandler";
    private final File mDirectory;
    private final Shell mShell;

    public SuFilePathHandler(File directory) {
        mDirectory = directory;
        mShell = Shell.getShell();
    }

    @Override
    @WorkerThread
    @NonNull
    public WebResourceResponse handle(@NonNull String path) {
        try {
            File file = new File(mDirectory, path);
            if (!file.getCanonicalPath().startsWith(mDirectory.getCanonicalPath())) {
                Log.e(TAG, "Path traversal attempt: " + path);
                return new WebResourceResponse(null, null, null);
            }

            SuFile suFile = new SuFile(file.getAbsolutePath());
            if (suFile.exists()) {
                InputStream is = SuFileInputStream.open(suFile);
                if (path.endsWith(".svgz")) {
                    is = new GZIPInputStream(is);
                }
                String mimeType = guessMimeType(path);
                return new WebResourceResponse(mimeType, null, is);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error opening path: " + path, e);
        }
        return new WebResourceResponse(null, null, null);
    }

    private String guessMimeType(String path) {
        String mime = URLConnection.guessContentTypeFromName(path);
        if (mime == null) {
            if (path.endsWith(".js")) return "application/javascript";
            if (path.endsWith(".css")) return "text/css";
            if (path.endsWith(".json")) return "application/json";
            if (path.endsWith(".html")) return "text/html";
            return "text/plain";
        }
        return mime;
    }
}
