package com.freerunner.kernelmanager;

import android.annotation.SuppressLint;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;

import com.freerunner.kernelmanager.utils.JsInterface;
import com.freerunner.kernelmanager.web.SuFilePathHandler;

import java.io.File;

public class WebUIActivity extends AppCompatActivity {

    public static final String EXTRA_MODULE_ID = "module_id";
    private WebView webView;
    private WebViewAssetLoader assetLoader;

    @Override
    @SuppressLint("SetJavaScriptEnabled")
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);

        String moduleId = getIntent().getStringExtra(EXTRA_MODULE_ID);
        if (moduleId == null) {
            finish();
            return;
        }
        File moduleWebRoot = new File("/data/adb/modules/" + moduleId + "/webroot");
        assetLoader = new WebViewAssetLoader.Builder()
                .setDomain("mui.kernelsu.org")
                .addPathHandler("/", new SuFilePathHandler(moduleWebRoot))
                .build();
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }
        });
        webView.addJavascriptInterface(new JsInterface(this, webView), "ksu");
        webView.loadUrl("https://mui.kernelsu.org/index.html");
    }
}
