package com.freerunner.kernelmanager.utils;

import android.content.Context;
import android.os.Environment;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable; // Added import for @Nullable

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator; // Added import for Comparator
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import timber.log.Timber;

public class LogManager {

    private static volatile LogManager INSTANCE;
    private File mLogDir;
    private File mCurrentLogFile;
    private final ExecutorService mLogExecutor = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat mFileDateFormat = new SimpleDateFormat("yyyyMMdd", Locale.US);
    private final SimpleDateFormat mLogDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);

    private static final String LOG_DIR_NAME = "logs";
    private static final String LOG_PREFIX = "kernel_manager_";
    private static final String LOG_SUFFIX = ".log";
    private static final long MAX_LOG_SIZE = 5 * 1024 * 1024; // 5MB
    private static final int MAX_LOG_FILES = 5;

    private LogManager() {
    }

    public static LogManager getInstance() {
        if (INSTANCE == null) {
            synchronized (LogManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new LogManager();
                }
            }
        }
        return INSTANCE;
    }

    public void init(Context context) {
    if (mLogDir != null) return;
    File storageDir = context.getExternalFilesDir(null);
    if (storageDir == null) {
        storageDir = context.getFilesDir();
    }

    mLogDir = new File(storageDir, LOG_DIR_NAME);
    if (!mLogDir.exists()) {
            if (!mLogDir.mkdirs()) {
                 Timber.e("Failed to create log directory: %s", mLogDir.getAbsolutePath());
                 mLogDir = null;
                 return;
            }
        }

        mCurrentLogFile = new File(mLogDir, LOG_PREFIX + mFileDateFormat.format(new Date()) + LOG_SUFFIX);
        Timber.i("LogManager initialized. Log file: %s", mCurrentLogFile.getAbsolutePath());
        rotateLogsAsync();
    }

    private void writeLog(String level, String tag, String message) {
        if (mLogDir == null || mCurrentLogFile == null || mLogExecutor.isShutdown()) {
             android.util.Log.println(getLogPriority(level), tag, message);
             return;
        }

        mLogExecutor.submit(() -> {
            try {
                checkLogRotation();

                String logEntry = String.format(Locale.US, "[%s] [%s] [%s] %s\n",
                        mLogDateFormat.format(new Date()),
                        level,
                        tag,
                        message);

                if (!mCurrentLogFile.exists()) {
                    mCurrentLogFile.createNewFile();
                }

                try (BufferedWriter writer = new BufferedWriter(new FileWriter(mCurrentLogFile, true))) {
                    writer.write(logEntry);
                }
            } catch (IOException e) {
                android.util.Log.e("LogManagerFileError", "Failed to write log entry", e);
            } catch (Exception e) {
                android.util.Log.e("LogManagerUnexpected", "Unexpected error writing log", e);
            }
        });
    }

    private int getLogPriority(String level) {
         switch(level) {
             case "DEBUG": return android.util.Log.DEBUG;
             case "INFO": return android.util.Log.INFO;
             case "WARN": return android.util.Log.WARN;
             case "ERROR": return android.util.Log.ERROR;
             default: return android.util.Log.VERBOSE;
         }
    }


    private void checkLogRotation() {
        if (mLogDir == null || mCurrentLogFile == null) return;

        String today = mFileDateFormat.format(new Date());
        boolean needsRotation = false;

        if (!mCurrentLogFile.getName().contains(today)) {
            mCurrentLogFile = new File(mLogDir, LOG_PREFIX + today + LOG_SUFFIX);
            needsRotation = true;
        }
        else if (mCurrentLogFile.exists() && mCurrentLogFile.length() > MAX_LOG_SIZE) {
            mCurrentLogFile = new File(mLogDir, LOG_PREFIX + today + "_" + System.currentTimeMillis() + LOG_SUFFIX);
            needsRotation = true;
        }

        if (needsRotation) {
            rotateLogsInternal();
        }
    }

    private void rotateLogsAsync() {
         if (mLogDir == null || mLogExecutor.isShutdown()) return;
         mLogExecutor.submit(this::rotateLogsInternal);
    }

    private void rotateLogsInternal() {
        if (mLogDir == null) return;

        File[] logFiles = mLogDir.listFiles((dir, name) -> name.startsWith(LOG_PREFIX) && name.endsWith(LOG_SUFFIX));
        if (logFiles != null && logFiles.length > MAX_LOG_FILES) {
            Arrays.sort(logFiles, Comparator.comparingLong(File::lastModified));
            int filesToDelete = logFiles.length - MAX_LOG_FILES;
            for (int i = 0; i < filesToDelete; i++) {
                 if (!logFiles[i].delete()) {
                     Timber.w("Failed to delete old log file: %s", logFiles[i].getName());
                 } else {
                     Timber.i("Deleted old log file: %s", logFiles[i].getName());
                 }
            }
        }
    }

    public void d(String tag, String message) {
        writeLog("DEBUG", tag, message);
    }

    public void i(String tag, String message) {
        writeLog("INFO", tag, message);
    }

    public void w(String tag, String message) {
        writeLog("WARN", tag, message);
    }

    public void e(String tag, String message, @Nullable Throwable throwable) {
        String fullMessage = message + (throwable == null ? "" : "\n" + android.util.Log.getStackTraceString(throwable));
        writeLog("ERROR", tag, fullMessage);
    }

    public void logCommand(String command, String result) {
        String message = String.format("CMD: %s\nRESULT: %s", command, result);
        writeLog("DEBUG", "RootUtils", message);
    }

    public List<File> getLogFiles() {
        if (mLogDir == null) return Collections.emptyList();

        File[] logFiles = mLogDir.listFiles((dir, name) -> name.startsWith(LOG_PREFIX) && name.endsWith(LOG_SUFFIX));
        if (logFiles != null) {
            List<File> fileList = new ArrayList<>(Arrays.asList(logFiles));
            fileList.sort((f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));
            return fileList;
        }
        return Collections.emptyList();
    }

    public void clearLogs() {
        if (mLogDir == null || mLogExecutor.isShutdown()) return;
        mLogExecutor.submit(() -> {
            List<File> logFiles = getLogFiles();
            for (File file : logFiles) {
                if (!file.delete()) {
                    Timber.w("Failed to delete log file during clear: %s", file.getName());
                }
            }
            mCurrentLogFile = new File(mLogDir, LOG_PREFIX + mFileDateFormat.format(new Date()) + LOG_SUFFIX);
            Timber.i("All log files cleared.");
        });
    }

    @Nullable
    public File exportLogs() {
        if (mLogDir == null) return null;

        File exportFile = new File(mLogDir, "kernel_manager_export_" + System.currentTimeMillis() + ".log");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(exportFile, false))) {
            List<File> logFiles = getLogFiles();
            Collections.reverse(logFiles);

            for (File logFile : logFiles) {
                writer.write("--- START OF FILE: " + logFile.getName() + " ---\n\n");
                try (java.util.Scanner scanner = new java.util.Scanner(logFile)) {
                    while (scanner.hasNextLine()) {
                        writer.write(scanner.nextLine() + "\n");
                    }
                } catch (IOException readEx) {
                     writer.write("!!! FAILED TO READ FILE: " + readEx.getMessage() + " !!!\n");
                }
                writer.write("\n--- END OF FILE: " + logFile.getName() + " ---\n\n");
            }
            Timber.i("Logs exported to: %s", exportFile.getAbsolutePath());
            return exportFile;
        } catch (IOException e) {
            Timber.e(e, "Failed to export logs");
            if (exportFile.exists()) exportFile.delete();
            return null;
        }
    }

    public void shutdown() {
        Timber.d("Shutting down LogManager ExecutorService.");
        mLogExecutor.shutdown();
        try {
            if (!mLogExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                mLogExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mLogExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
