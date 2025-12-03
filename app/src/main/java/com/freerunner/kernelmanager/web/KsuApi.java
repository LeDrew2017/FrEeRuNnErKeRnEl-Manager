package com.freerunner.kernelmanager.web;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import com.topjohnwu.superuser.Shell;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class KsuApi {
    private final Activity activity;
    private final String moduleId;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public KsuApi(Activity activity, String moduleId) {
        this.activity = activity;
        this.moduleId = moduleId;
    }

    @JavascriptInterface
    public int getVersionCode() {
        return 11000; 
    }

    @JavascriptInterface
    public void toast(String message) {
        activity.runOnUiThread(() -> 
            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
        );
    }

    @JavascriptInterface
    public String exec(String command) {
        List<String> output = Shell.cmd(command).exec().getOut();
        return String.join("\n", output);
    }

    @JavascriptInterface
    public void execBackground(String command) {
        executor.submit(() -> Shell.cmd(command).exec());
    }

    @JavascriptInterface
    public boolean copyToClipboard(String text) {
        try {
            ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("ModuleWebUI", text);
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    @JavascriptInterface
    public String getModuleId() {
        return moduleId;
    }

    @JavascriptInterface
    public void fullScreen(boolean enable) {
        activity.runOnUiThread(() -> {
            if (enable) {
                 activity.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            } else {
                 activity.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }
        });
    }
}
