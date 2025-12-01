package com.freerunner.kernelmanager.fragments;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.ScrollingMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.RootUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class LogViewerFragment extends Fragment {

    private TextView mLogTextView;
    private ProgressBar mProgressBar;
    private ScrollView mScrollView;
    private EditText mSearchFilter;
    private LogManager mLogManager;
    private RootUtils mRootUtils;
    private ExecutorService mExecutor;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private ActivityResultLauncher<String> mSaveFileLauncher;
    private File mTempExportFile = null;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mSaveFileLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/plain"), this::onSaveFilePicked);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_log_viewer, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mLogTextView = view.findViewById(R.id.text_log_content);
        mProgressBar = view.findViewById(R.id.logs_progress_bar);
        mScrollView = view.findViewById(R.id.log_scroll_view);
        mSearchFilter = view.findViewById(R.id.edit_log_filter);
        Button refreshButton = view.findViewById(R.id.button_refresh_logs);
        Button clearButton = view.findViewById(R.id.button_clear_logs);
        Button exportButton = view.findViewById(R.id.button_export_logs);
        Button showAllButton = view.findViewById(R.id.button_show_all_logs);

        mLogTextView.setMovementMethod(new ScrollingMovementMethod());
        mLogTextView.setVerticalScrollBarEnabled(true);
        mLogTextView.setScrollBarStyle(View.SCROLLBARS_INSIDE_INSET);

        if (mExecutor == null || mExecutor.isShutdown()) {
            mExecutor = Executors.newSingleThreadExecutor();
        }

        mLogManager = LogManager.getInstance();
        mRootUtils = RootUtils.getInstance();

        if (mSearchFilter != null) {
            mSearchFilter.setVisibility(View.VISIBLE);
            String packageName = requireContext().getPackageName();
            String defaultFilter = packageName.substring(packageName.lastIndexOf('.') + 1);
            mSearchFilter.setText(defaultFilter);
        }

        refreshButton.setOnClickListener(v -> loadLogs(false));
        clearButton.setOnClickListener(v -> clearLogs());
        exportButton.setOnClickListener(v -> showExportOptions());
        if (showAllButton != null) {
            showAllButton.setOnClickListener(v -> loadLogs(true));
        }

        loadLogs(false);
    }

    private void loadLogs(boolean showAll) {
        if (!isAdded()) return;
        mProgressBar.setVisibility(View.VISIBLE);
        mLogTextView.setText("");

        String filterText = "";
        if (!showAll && mSearchFilter != null) {
            filterText = mSearchFilter.getText().toString().trim();
        }

        final String finalFilter = filterText;

        mExecutor.submit(() -> {
            StringBuilder logBuilder = new StringBuilder();
            List<String> lines = new LinkedList<>();

            try {
                String command;
                if (showAll || finalFilter.isEmpty()) {
                    command = "logcat -d -v time -t 1000";
                    logBuilder.append("=== SHOWING LAST 1000 LINES (ALL) ===\n\n");
                } else {
                    command = "logcat -d -v time | grep -i \"" + finalFilter + "\" | tail -1000";
                    logBuilder.append("=== FILTERED LOGS ===\n");
                    logBuilder.append("Filter: ").append(finalFilter).append("\n\n");
                }

                Process process = Runtime.getRuntime().exec(new String[]{"sh", "-c", command});

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        lines.add(line);
                    }

                    process.waitFor();

                    if (lines.isEmpty()) {
                        logBuilder.append("No logs found");
                        if (!finalFilter.isEmpty()) {
                            logBuilder.append(" matching filter: ").append(finalFilter);
                        }
                        logBuilder.append(".\n\n");
                        logBuilder.append("Try a different filter or click 'Show All'.");
                    } else {
                        logBuilder.append("Showing ").append(lines.size()).append(" lines\n\n");

                        for (String l : lines) {
                            logBuilder.append(l).append("\n");
                        }
                    }
                }
            } catch (Exception e) {
                logBuilder.append("=== FAILED TO READ LOGCAT ===\n");
                logBuilder.append("Error: ").append(e.getMessage()).append("\n\n");
            } finally {
                mHandler.post(() -> {
                    if (isAdded()) {
                        mProgressBar.setVisibility(View.GONE);
                        mLogTextView.setText(logBuilder.toString());
                        mScrollView.post(() -> mScrollView.fullScroll(View.FOCUS_DOWN));
                    }
                });
            }
        });
    }

    private void clearLogs() {
        mExecutor.submit(() -> {
            try {
                Runtime.getRuntime().exec("logcat -c").waitFor();
                mHandler.post(() -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Logcat cleared", Toast.LENGTH_SHORT).show();
                        mHandler.postDelayed(() -> loadLogs(false), 500);
                    }
                });
            } catch (Exception e) {
                mHandler.post(() -> {
                    if (isAdded()) {
                        Toast.makeText(getContext(), "Failed to clear logs: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void showExportOptions() {
        if (getContext() == null) return;
        CharSequence[] options = {"Save to Internal Storage", "Copy to Clipboard"};

        new AlertDialog.Builder(getContext())
                .setTitle("Export Logs")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        exportLogsToFile();
                    } else {
                        copyLogsToClipboard();
                    }
                })
                .show();
    }

    private void exportLogsToFile() {
        if (getContext() == null) {
            Toast.makeText(getContext(), "Error: Cannot get context.", Toast.LENGTH_SHORT).show();
            return;
        }

        final File tempDir = getContext().getCacheDir();
        if (tempDir == null) {
            Toast.makeText(getContext(), "Error: Cannot get cache directory.", Toast.LENGTH_SHORT).show();
            return;
        }

        mProgressBar.setVisibility(View.VISIBLE);

        String filterText = "";
        if (mSearchFilter != null) {
            filterText = mSearchFilter.getText().toString().trim();
        }

        final String finalFilter = filterText;

        mExecutor.submit(() -> {
            File exportFile = null;
            String errorMessage = null;

            try {
                exportFile = new File(tempDir, "KernelManager_Logcat_Export.txt");

                String command;
                if (finalFilter.isEmpty()) {
                    command = "logcat -d -v time";
                } else {
                    command = "logcat -d -v time | grep -i \"" + finalFilter + "\"";
                }

                Process process = Runtime.getRuntime().exec(new String[]{"sh", "-c", command});

                try (FileOutputStream fos = new FileOutputStream(exportFile);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {

                    String line;
                    while ((line = reader.readLine()) != null) {
                        fos.write((line + "\n").getBytes());
                    }

                    process.waitFor();
                }
            } catch (Exception e) {
                errorMessage = "Export failed: " + e.getMessage();
                if (exportFile != null) {
                    exportFile.delete();
                }
                exportFile = null;
            }

            final File finalExportFile = exportFile;
            final String finalErrorMessage = errorMessage;

            mHandler.post(() -> {
                if (isAdded()) {
                    if (finalExportFile != null) {
                        mTempExportFile = finalExportFile;
                        String suggestedName = finalExportFile.getName();
                        mSaveFileLauncher.launch(suggestedName);
                    } else {
                        mProgressBar.setVisibility(View.GONE);
                        String toastMessage = (finalErrorMessage != null) ? finalErrorMessage : "Failed to export logs";
                        Toast.makeText(getContext(), toastMessage, Toast.LENGTH_LONG).show();
                    }
                }
            });
        });
    }

    private void copyLogsToClipboard() {
        if (getContext() == null) return;
        mProgressBar.setVisibility(View.VISIBLE);

        String filterText = "";
        if (mSearchFilter != null) {
            filterText = mSearchFilter.getText().toString().trim();
        }
        final String finalFilter = filterText;

        mExecutor.submit(() -> {
            StringBuilder logBuilder = new StringBuilder();
            try {
                String command;
                if (finalFilter.isEmpty()) {
                    command = "logcat -d -v time -t 2000";
                } else {
                    command = "logcat -d -v time | grep -i \"" + finalFilter + "\" | tail -2000";
                }

                Process process = Runtime.getRuntime().exec(new String[]{"sh", "-c", command});
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        logBuilder.append(line).append("\n");
                    }
                    process.waitFor();
                }
            } catch (Exception e) {
                logBuilder.append("Error copying logs: ").append(e.getMessage());
            }

            mHandler.post(() -> {
                if (isAdded() && getContext() != null) {
                    mProgressBar.setVisibility(View.GONE);
                    ClipboardManager clipboard = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        ClipData clip = ClipData.newPlainText("KernelManager Logs", logBuilder.toString());
                        clipboard.setPrimaryClip(clip);
                        Toast.makeText(getContext(), "Logs copied to clipboard", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(getContext(), "Failed to access clipboard", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private void onSaveFilePicked(Uri destinationUri) {
        if (destinationUri == null) {
            if (isAdded()) {
                mProgressBar.setVisibility(View.GONE);
            }
            if (mTempExportFile != null) {
                mTempExportFile.delete();
            }
            mTempExportFile = null;
            return;
        }

        if (mTempExportFile == null) {
            if (isAdded()) {
                mProgressBar.setVisibility(View.GONE);
            }
            Toast.makeText(getContext(), "Error: Temporary log file not found.", Toast.LENGTH_SHORT).show();
            return;
        }

        mExecutor.submit(() -> {
            boolean success = copyFileToUri(mTempExportFile, destinationUri);
            mTempExportFile.delete();
            mTempExportFile = null;

            mHandler.post(() -> {
                if (isAdded()) {
                    mProgressBar.setVisibility(View.GONE);
                    if (success) {
                        Toast.makeText(getContext(), "Logs saved successfully", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(getContext(), "Failed to save logs", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        });
    }

    private boolean copyFileToUri(File source, Uri dest) {
        if (getContext() == null) return false;
        try (InputStream in = new FileInputStream(source);
             OutputStream out = getContext().getContentResolver().openOutputStream(dest)) {

            if (out == null) return false;

            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandler.removeCallbacksAndMessages(null);
        mExecutor.shutdown();
        try {
            if (!mExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                mExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
