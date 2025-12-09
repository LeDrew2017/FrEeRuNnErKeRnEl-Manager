package com.freerunner.kernelmanager.managers;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import com.freerunner.kernelmanager.IKsuInterface;
import com.freerunner.kernelmanager.services.KsuService;
import com.freerunner.kernelmanager.utils.Natives;
import com.topjohnwu.superuser.ipc.RootService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RootAccessManager {
    private static final String TAG = "RootAccessManager";
    private static RootAccessManager instance;
    private IKsuInterface ksuService;
    private boolean isBound = false;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.d(TAG, "KsuService connected via RootService");
            ksuService = IKsuInterface.Stub.asInterface(service);
            isBound = true;
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.d(TAG, "KsuService disconnected");
            ksuService = null;
            isBound = false;
        }
    };

    public static synchronized RootAccessManager getInstance() {
        if (instance == null) {
            instance = new RootAccessManager();
        }
        return instance;
    }

    public void bind(Context context) {
        if (!isBound) {
            Intent intent = new Intent(context, KsuService.class);
            RootService.bind(intent, connection);
        }
    }

    public void unbind(Context context) {
        if (isBound) {
            RootService.unbind(connection);
            isBound = false;
        }
    }

    public interface AppLoadCallback {
        void onAppsLoaded(List<AppInfo> apps);
        void onError(String error);
    }

    public void loadApps(AppLoadCallback callback) {
        if (ksuService == null) {
            callback.onError("Root Service not connected");
            return;
        }

        CompletableFuture.supplyAsync(() -> {
            List<AppInfo> items = new ArrayList<>();
            try {
                List<String> allowedPackages = ksuService.getAllowList();
                if (allowedPackages == null) allowedPackages = new ArrayList<>();
                for (String pkg : allowedPackages) {
                    AppInfo info = new AppInfo();
                    info.packageName = pkg;
                    info.hasRoot = true;
                    items.add(info);
                }
                
            } catch (RemoteException e) {
                Log.e(TAG, "Remote error fetching apps", e);
                return null;
            }
            return items;
        }, executor).thenAccept(result -> {
            if (result != null) {
                callback.onAppsLoaded(result);
            } else {
                callback.onError("Failed to load app list");
            }
        });
    }

    public boolean toggleRoot(String packageName, int uid, boolean enable) {
        Natives.Profile profile = Natives.getAppProfile(packageName, uid);
        if (profile == null) {
            profile = new Natives.Profile(packageName);
            profile.currentUid = uid;
            profile.uid = 0;
            profile.gid = 0;
        }
        
        profile.allowSu = enable;
        if (enable) {
            if (!profile.rootUseDefault && profile.groups.isEmpty()) {
               profile.rootUseDefault = true;
            }
        }
        
        return Natives.setAppProfile(profile);
    }

    public static class AppInfo {
        public String label;
        public String packageName;
        public int uid;
        public boolean hasRoot;
    }
}
