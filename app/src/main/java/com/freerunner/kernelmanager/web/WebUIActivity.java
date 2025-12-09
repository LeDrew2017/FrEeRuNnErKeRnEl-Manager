package com.freerunner.kernelmanager.web;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.freerunner.kernelmanager.R;
import com.topjohnwu.superuser.io.SuFile;

import java.io.File;

public class WebUIActivity extends AppCompatActivity {

    public static final String EXTRA_MODULE_ID = "module_id";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_MODULE_NAME = "module_name";

    private WebView webView;
    private KsuApi ksuApi;
    private ValueCallback<Uri[]> filePathCallback;

    private final ActivityResultLauncher<Intent> fileChooserLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (filePathCallback != null) {
                    Uri[] results = null;
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        if (result.getData().getClipData() != null) {
                            int count = result.getData().getClipData().getItemCount();
                            results = new Uri[count];
                            for (int i = 0; i < count; i++) {
                                results[i] = result.getData().getClipData().getItemAt(i).getUri();
                            }
                        } else if (result.getData().getData() != null) {
                            results = new Uri[]{result.getData().getData()};
                        }
                    }
                    filePathCallback.onReceiveValue(results);
                    filePathCallback = null;
                }
            }
    );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_web_ui);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        String moduleId = getIntent().getStringExtra(EXTRA_MODULE_ID);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (title == null) title = getIntent().getStringExtra(EXTRA_MODULE_NAME);

        if (title != null) setTitle(title);
        if (moduleId == null) {
            Toast.makeText(this, "Invalid module ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        webView = findViewById(R.id.web_view);
        setupWebView(moduleId);
        loadModule(moduleId);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView(String moduleId) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }
        ksuApi = new KsuApi(this, moduleId);
        webView.addJavascriptInterface(ksuApi, "ksu");
        webView.addJavascriptInterface(ksuApi, "KernelSU");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url.startsWith("http") || url.startsWith("https")) {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                    return true;
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (WebUIActivity.this.filePathCallback != null) {
                    WebUIActivity.this.filePathCallback.onReceiveValue(null);
                }
                WebUIActivity.this.filePathCallback = filePathCallback;

                Intent intent = fileChooserParams.createIntent();
                try {
                    fileChooserLauncher.launch(intent);
                } catch (Exception e) {
                    WebUIActivity.this.filePathCallback = null;
                    return false;
                }
                return true;
            }
        });
    }

    private void loadModule(String moduleId) {
        File installed = new File("/data/adb/modules/" + moduleId + "/webroot/index.html");
        SuFile update = new SuFile("/data/adb/modules_update/" + moduleId + "/webroot/index.html");

        if (update.exists()) {
            webView.loadUrl("file://" + update.getAbsolutePath());
        } else if (installed.exists()) {
            webView.loadUrl("file://" + installed.getAbsolutePath());
        } else {
            Toast.makeText(this, "No WebUI found for this module", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    public static void launch(Context context, String moduleId, String title) {
        Intent intent = new Intent(context, WebUIActivity.class);
        intent.putExtra(EXTRA_MODULE_ID, moduleId);
        intent.putExtra(EXTRA_TITLE, title);
        context.startActivity(intent);
    }
}
