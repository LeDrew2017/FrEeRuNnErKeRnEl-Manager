package com.freerunner.kernelmanager.utils;

import androidx.annotation.NonNull;

import com.freerunner.kernelmanager.BuildConfig;
import com.topjohnwu.superuser.Shell;
import com.topjohnwu.superuser.io.SuFileOutputStream;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import timber.log.Timber;

public class RootUtils {

    private static final String TAG = "RootUtils";
    private static volatile RootUtils INSTANCE;

    private final ExecutorService mExecutor = Executors.newCachedThreadPool();

    public interface RootCommandCallback {
        void onResult(String output);
    }

    public interface LiveCallback {
        void onLine(String line);
        void onComplete(int exitCode);
    }

    public interface ShellResultCallback {
        void onResult(int exitCode, String stdout, String stderr);
    }

    private RootUtils() {
        Timber.tag(TAG).i("RootUtils initialized.");
    }

    public static RootUtils getInstance() {
        if (INSTANCE == null) {
            synchronized (RootUtils.class) {
                if (INSTANCE == null) {
                    INSTANCE = new RootUtils();
                }
            }
        }
        return INSTANCE;
    }

    @NonNull
    public String executeCommand(String command) {
        Future<Shell.Result> future = mExecutor.submit(() ->
                Shell.cmd(command).exec()
        );

        try {
            Shell.Result result = future.get(15, TimeUnit.SECONDS);

            List<String> out = result.getOut();
            String output = String.join("\n", out).trim();

            if (result.isSuccess() && BuildConfig.DEBUG) {
                Timber.tag(TAG).d("Cmd OK: %s\nResult: %s", command, output);
            }

            if (result.isSuccess()) {
                return output;
            } else {
                String errorOutput = String.join("\n", result.getErr()).trim();
                String stdout = String.join("\n", result.getOut()).trim();
                int exitCode = result.getCode();

                String logMessage = String.format(Locale.US,
                        "Command failed: %s\nExit Code: %d\nSTDERR:\n%s\nSTDOUT:\n%s",
                        command, exitCode, errorOutput, stdout);

                Timber.tag(TAG).e(new RootCommandException("Exit Code: " + exitCode + " - " + errorOutput), logMessage);

                return "";
            }
        } catch (TimeoutException e) {
            future.cancel(true);
            Timber.tag(TAG).e(e, "Command timed out: %s", command);
        } catch (Exception e) {
            Timber.tag(TAG).e(e, "Command execution error: %s", command);
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }
        return "";
    }

    public void executeCommandAsync(String command, RootCommandCallback callback) {
        Shell.cmd(command).submit(result -> {
            if (result.isSuccess()) {
                String output = String.join("\n", result.getOut()).trim();
                if (BuildConfig.DEBUG) {
                    Timber.tag(TAG).d("Async Cmd: %s\nResult: %s", command, output);
                }
                if (callback != null) {
                    callback.onResult(output);
                }
            } else {
                String error = String.join("\n", result.getErr()).trim();
                Timber.tag(TAG).e(new RootCommandException(error), "Async Command failed: %s", command);
                if (callback != null) {
                    callback.onResult("");
                }
            }
        });
    }

    public void executeCommandLive(String command, LiveCallback callback) {
        mExecutor.submit(() -> {
            List<String> liveOutput = new ArrayList<String>() {
                @Override
                public boolean add(String s) {
                    if (callback != null) {
                        callback.onLine(s);
                    }
                    return super.add(s);
                }
            };

            Shell.Result result = Shell.cmd(command).to(liveOutput).exec();

            if (callback != null) {
                callback.onComplete(result.getCode());
            }
        });
    }

    public void executeCommandWithResult(String command, ShellResultCallback callback) {
        Shell.cmd(command).submit(result -> {
            int code = result.getCode();
            String stdout = String.join("\n", result.getOut());
            String stderr = String.join("\n", result.getErr());

            if (callback != null) {
                callback.onResult(code, stdout, stderr);
            }
        });
    }

    public boolean writeToFile(String path, String value) {
        try (OutputStream os = SuFileOutputStream.open(path)) {
            os.write(value.getBytes(StandardCharsets.UTF_8));
            if (BuildConfig.DEBUG) {
                Timber.tag(TAG).d("Write OK: %s\nValue: %s", path, value);
            }
            return true;
        } catch (IOException e) {
            Timber.tag(TAG).e(e, "Failed to write to file: %s", path);
            if (BuildConfig.DEBUG) {
                Timber.tag(TAG).d("Write FAIL: %s\nValue: %s", path, value);
            }
            return false;
        }
    }

    @NonNull
    public String readFromFile(String path) {
        String command = "cat " + path;
        return executeCommand(command);
    }

    public void readFromFileAsync(String path, RootCommandCallback callback) {
        String command = "cat " + path;
        executeCommandAsync(command, callback);
    }

    public boolean fileExists(String path) {
        String command = "[ -e " + path + " ] && echo 1 || echo 0";
        String result = executeCommand(command);
        return "1".equals(result);
    }

    public static class RootCommandException extends Exception {
        public RootCommandException(String message) {
            super(message);
        }
    }

    public boolean executeWriteCommand(String path, String value) {
        String command = String.format(Locale.ROOT, "echo \"%s\" > %s", value, path);
        Timber.tag(TAG).d("Executing write command: %s", command);

        Future<Shell.Result> future = mExecutor.submit(() ->
                Shell.cmd(command).exec()
        );

        try {
            Shell.Result result = future.get(5, TimeUnit.SECONDS);
            if (result.isSuccess()) {
                Timber.tag(TAG).d("Write command OK: %s", command);
                return true;
            } else {
                String errorOutput = String.join("\n", result.getErr()).trim();
                int exitCode = result.getCode();
                Timber.tag(TAG).e(new RootCommandException("Exit Code: " + exitCode + " - " + errorOutput),
                        "Write command FAILED: %s", command);
                return false;
            }
        } catch (TimeoutException e) {
            future.cancel(true);
            Timber.tag(TAG).e(e, "Write command timed out: %s", command);
            return false;
        } catch (Exception e) {
            Timber.tag(TAG).e(e, "Write command execution error: %s", command);
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    public void shutdownExecutor() {
        Timber.tag(TAG).d("Shutting down RootUtils ExecutorService.");
        mExecutor.shutdown();
        try {
            if (!mExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                mExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
