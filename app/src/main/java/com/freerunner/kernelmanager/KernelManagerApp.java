package com.freerunner.kernelmanager;

import android.app.Application;
import com.freerunner.kernelmanager.utils.DeviceValidator;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.Natives;
import com.freerunner.kernelmanager.utils.RootManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import timber.log.Timber;

public class KernelManagerApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();

        if (BuildConfig.DEBUG) {
            Timber.plant(new Timber.DebugTree());
        }
        LogManager.getInstance().init(this);

        try {
            Natives.becomeManager(getPackageName());
        } catch (Throwable t) {
            Timber.e(t, "Error during becomeManager");
        }

        RootManager.init(this);
        Timber.d("KernelManager Application Started");
    }

    @Override
    public void onTerminate() {
        super.onTerminate();
        RootUtils.getInstance().shutdownExecutor();
        LogManager.getInstance().shutdown();
        DeviceValidator.getInstance().shutdownExecutor();
    }
}
