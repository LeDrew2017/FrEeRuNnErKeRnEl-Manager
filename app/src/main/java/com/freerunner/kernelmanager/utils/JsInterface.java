package com.freerunner.kernelmanager.utils;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.Toast;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.gson.Gson;
import com.freerunner.kernelmanager.utils.RootUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class JsInterface {
    private final Activity mActivity;
    private final WebView mWebView;
    private final Gson mGson;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    public JsInterface(Activity activity, WebView webView) {
        this.mActivity = activity;
        this.mWebView = webView;
        this.mGson = new Gson();
    }

    @JavascriptInterface
    public void toast(String message) {
        mHandler.post(() ->
            Toast.makeText(mActivity, message, Toast.LENGTH_SHORT).show()
        );
    }

    @JavascriptInterface
    public void exec(String command, String args, String callback) {
        exec(command, callback);
    }

    @JavascriptInterface
    public void exec(String command, String callback) {
        RootUtils.getInstance().executeCommandWithResult(command, (exitCode, stdout, stderr) -> {
            mHandler.post(() -> {
                try {
                    String safeStdout = JSONObject.quote(stdout);
                    String safeStderr = JSONObject.quote(stderr);

                    String js = String.format(
                        "(function() { try { %s(%d, %s, %s); } catch(e) { console.error(e); } })();",
                        callback, exitCode, safeStdout, safeStderr
                    );

                    mWebView.evaluateJavascript(js, null);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        });
    }

    @JavascriptInterface
    public void fullScreen(boolean enable) {
        mHandler.post(() -> {
            Window window = mActivity.getWindow();
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                if (enable) {
                    controller.hide(WindowInsetsCompat.Type.systemBars());
                    controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars());
                }
            }
        });
    }

    @JavascriptInterface
    public void spawn(String command, String args, String options, String callbackFunc) {
        StringBuilder fullCmd = new StringBuilder(command);
        try {
            if (args != null && !args.isEmpty()) {
                JSONArray argArray = new JSONArray(args);
                for (int i = 0; i < argArray.length(); i++) {
                    fullCmd.append(" ").append(argArray.getString(i));
                }
            }
        } catch (JSONException e) {

        }
        RootUtils.getInstance().executeCommandWithResult(fullCmd.toString(), (exitCode, stdout, stderr) -> {
            mHandler.post(() -> {
                try {
                    if (!stdout.isEmpty()) {
                        String jsData = String.format("%s.stdout.emit('data', %s);", callbackFunc, JSONObject.quote(stdout));
                        mWebView.evaluateJavascript(jsData, null);
                    }
                    if (!stderr.isEmpty()) {
                        String jsErr = String.format("%s.stderr.emit('data', %s);", callbackFunc, JSONObject.quote(stderr));
                        mWebView.evaluateJavascript(jsErr, null);
                    }
                    String jsExit = String.format("%s.emit('exit', %d);", callbackFunc, exitCode);
                    mWebView.evaluateJavascript(jsExit, null);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        });
    }
}
