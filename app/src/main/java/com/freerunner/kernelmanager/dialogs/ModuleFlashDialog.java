package com.freerunner.kernelmanager.dialogs;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class ModuleFlashDialog extends BottomSheetDialog {

    private TextView mTextOutput;
    private ScrollView mScrollView;
    private Button mBtnReboot;
    private Button mBtnClose;

    private final Uri mZipUri;
    private final String mActionScriptPath;
    private final String mCustomCommand;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    public ModuleFlashDialog(@NonNull Context context, @Nullable Uri zipUri, @Nullable String actionScriptPath) {
        super(context);
        this.mZipUri = zipUri;
        this.mActionScriptPath = actionScriptPath;
        this.mCustomCommand = null;
    }

    public ModuleFlashDialog(@NonNull Context context, String command) {
        super(context);
        this.mCustomCommand = command;
        this.mZipUri = null;
        this.mActionScriptPath = null;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dialog_module_flash);

        mTextOutput = findViewById(R.id.text_flash_output);
        mScrollView = findViewById(R.id.scroll_flash_output);
        mBtnReboot = findViewById(R.id.btn_flash_reboot);
        mBtnClose = findViewById(R.id.btn_flash_close);

        if (mBtnReboot != null) {
            mBtnReboot.setEnabled(false);
            mBtnReboot.setOnClickListener(v -> {
                RootUtils.getInstance().executeCommand("reboot");
                dismiss();
            });
        }
        if (mBtnClose != null) {
            mBtnClose.setOnClickListener(v -> dismiss());
        }

        setCancelable(false);
        startProcess();
    }

    private void startProcess() {
        new Thread(() -> {
            if (mCustomCommand != null) {
                runCustomCommand();
            } else if (mActionScriptPath != null) {
                runActionScript();
            } else if (mZipUri != null) {
                installModule();
            }
        }).start();
    }

    private void runCustomCommand() {
        appendLog("--- Starting Operation ---");
        appendLog("Executing command:");
        appendLog(mCustomCommand);
        appendLog("------------------------------------------------");

        RootUtils.getInstance().executeCommandLive(mCustomCommand, new RootUtils.LiveCallback() {
            @Override
            public void onLine(String line) {
                appendLog(line);
            }

            @Override
            public void onComplete(int exitCode) {
                mHandler.post(() -> {
                    appendLog("------------------------------------------------");
                    if (exitCode == 0) {
                        appendLog("Success! Operation completed.");
                    } else {
                        appendLog("Failed! Exit Code: " + exitCode);
                    }
                });
            }
        });
    }

    private void runActionScript() {
        appendLog("Preparing execution environment...");
        String shellBinary = detectBusybox();
        appendLog("Using Shell: " + shellBinary);
        appendLog("Executing: " + mActionScriptPath);
        appendLog("------------------------------------------------");
        String command = shellBinary + " sh \"" + mActionScriptPath + "\"";
        RootUtils.getInstance().executeCommandLive(command, new RootUtils.LiveCallback() {
            @Override
            public void onLine(String line) {
                appendLog(line);
            }

            @Override
            public void onComplete(int exitCode) {
                mHandler.post(() -> {
                    appendLog("------------------------------------------------");
                    if (exitCode == 0) {
                        appendLog("Script finished successfully.");
                    } else {
                        appendLog("Script finished. Exit Code: " + exitCode);
                    }
                });
            }
        });
    }

    private void installModule() {
        appendLog("Preparing to install module...");

        File tempFile = copyToTemp(mZipUri);
        if (tempFile == null) {
            appendLog("Error: Failed to copy file to temp storage.");
            return;
        }
        appendLog("File copied to: " + tempFile.getAbsolutePath());

        String command = detectInstallCommand(tempFile.getAbsolutePath());
        if (command == null) {
            appendLog("Error: Unsupported Root Method. Could not find 'ksud' or 'magisk' binary.");
            tempFile.delete();
            return;
        }

        appendLog("Executing: " + command);
        appendLog("------------------------------------------------");

        RootUtils.getInstance().executeCommandLive(command, new RootUtils.LiveCallback() {
            @Override
            public void onLine(String line) {
                appendLog(line);
            }

            @Override
            public void onComplete(int exitCode) {
                mHandler.post(() -> {
                    appendLog("------------------------------------------------");
                    if (exitCode == 0) {
                        appendLog("Done! Reboot to apply changes.");
                        if (mBtnReboot != null) mBtnReboot.setEnabled(true);
                    } else {
                        appendLog("Installation Failed! (Exit Code: " + exitCode + ")");
                    }
                    tempFile.delete();
                });
            }
        });
    }

    private String detectBusybox() {
        RootUtils root = RootUtils.getInstance();
        if (root.fileExists("/data/adb/ksu/bin/busybox")) {
            return "/data/adb/ksu/bin/busybox";
        }
        if (root.fileExists("/data/adb/magisk/busybox")) {
            return "/data/adb/magisk/busybox";
        }
        return "sh";
    }

    private String detectInstallCommand(String filePath) {
        RootUtils root = RootUtils.getInstance();
        if (!root.executeCommand("which ksud").isEmpty()) {
            return "ksud module install \"" + filePath + "\"";
        }

        if (!root.executeCommand("which magisk").isEmpty()) {
            return "magisk --install-module \"" + filePath + "\"";
        }
        return null;
    }

    private File copyToTemp(Uri uri) {
        try {
            if (getContext() == null) return null;
            InputStream in = getContext().getContentResolver().openInputStream(uri);
            if (in == null) return null;

            File tempFile = new File(getContext().getCacheDir(), "flash_temp.zip");
            FileOutputStream out = new FileOutputStream(tempFile);
            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) > 0) out.write(buffer, 0, len);
            in.close();
            out.close();

            File finalFile = new File("/data/local/tmp/install_module.zip");
            RootUtils.getInstance().executeCommand("cp \"" + tempFile.getAbsolutePath() + "\" \"" + finalFile.getAbsolutePath() + "\"");
            tempFile.delete();

            return finalFile;
        } catch (Exception e) {
            appendLog("Copy Error: " + e.getMessage());
            return null;
        }
    }

    private void appendLog(String text) {
        mHandler.post(() -> {
            if (mTextOutput != null) {
                mTextOutput.append(text + "\n");
                if (mScrollView != null) mScrollView.fullScroll(View.FOCUS_DOWN);
            }
        });
    }
}
