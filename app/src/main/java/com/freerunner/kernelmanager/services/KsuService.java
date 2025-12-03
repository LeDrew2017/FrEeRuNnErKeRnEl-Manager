package com.freerunner.kernelmanager.services;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Process;
import androidx.annotation.NonNull;

import com.freerunner.kernelmanager.IKsuInterface;
import com.freerunner.kernelmanager.utils.Natives;
import com.topjohnwu.superuser.ipc.RootService;

import java.util.ArrayList;
import java.util.List;

public class KsuService extends RootService {

    @Override
    public IBinder onBind(@NonNull Intent intent) {
        return new KsuServiceStub();
    }

    private static class KsuServiceStub extends IKsuInterface.Stub {
        @Override
        public int getVersion() {
            return Natives.getVersion();
        }

        @Override
        public boolean isSuEnabled() {
            return Natives.isSuEnabled();
        }

        @Override
        public boolean setSuEnabled(boolean enable) {
            return Natives.setSuEnabled(enable);
        }

        @Override
        public boolean isSafeMode() {
            return Natives.isSafeMode();
        }

        @Override
        public boolean isZygiskEnabled() {
            return Natives.isZygiskEnabled();
        }

        @Override
        public Bundle getAppProfile(String packageName, int uid) {
            Natives.Profile profile = Natives.getAppProfile(packageName, uid);
            if (profile == null) return null;
            
            Bundle bundle = new Bundle();
            bundle.putString("name", profile.name);
            bundle.putInt("currentUid", profile.currentUid);
            bundle.putBoolean("allowSu", profile.allowSu);
            bundle.putBoolean("rootUseDefault", profile.rootUseDefault);
            bundle.putString("rootTemplate", profile.rootTemplate);
            bundle.putInt("uid", profile.uid);
            bundle.putInt("gid", profile.gid);
            bundle.putIntegerArrayList("groups", new ArrayList<>(profile.groups));
            bundle.putIntegerArrayList("capabilities", new ArrayList<>(profile.capabilities));
            bundle.putString("context", profile.context);
            bundle.putInt("namespace", profile.namespace);
            bundle.putBoolean("nonRootUseDefault", profile.nonRootUseDefault);
            bundle.putBoolean("umountModules", profile.umountModules);
            
            return bundle;
        }

        @Override
        public boolean setAppProfile(Bundle profileBundle) {
            if (profileBundle == null) return false;
            
            Natives.Profile profile = new Natives.Profile(profileBundle.getString("name"));
            profile.currentUid = profileBundle.getInt("currentUid");
            profile.allowSu = profileBundle.getBoolean("allowSu");
            profile.rootUseDefault = profileBundle.getBoolean("rootUseDefault");
            profile.rootTemplate = profileBundle.getString("rootTemplate");
            profile.uid = profileBundle.getInt("uid");
            profile.gid = profileBundle.getInt("gid");
            profile.groups = profileBundle.getIntegerArrayList("groups");
            profile.capabilities = profileBundle.getIntegerArrayList("capabilities");
            profile.context = profileBundle.getString("context");
            profile.namespace = profileBundle.getInt("namespace");
            profile.nonRootUseDefault = profileBundle.getBoolean("nonRootUseDefault");
            profile.umountModules = profileBundle.getBoolean("umountModules");

            return Natives.setAppProfile(profile);
        }

        @Override
        public boolean setKernelUmountEnabled(boolean enabled) {
            return Natives.setKernelUmountEnabled(enabled);
        }

        @Override
        public boolean isKernelUmountEnabled() {
            return Natives.isKernelUmountEnabled();
        }

        @Override
        public boolean setSuLogEnabled(boolean enabled) {
            return Natives.setSuLogEnabled(enabled);
        }

        @Override
        public boolean isSuLogEnabled() {
            return Natives.isSuLogEnabled();
        }

        @Override
        public List<String> getAllowList() {
            List<String> pkgList = new ArrayList<>();
            int[] uids = Natives.getAllowList();
            if (uids == null) return pkgList;

            PackageManager pm = getPackageManager();
            for (int uid : uids) {
                String[] pkgs = pm.getPackagesForUid(uid);
                if (pkgs != null) {
                    for (String pkg : pkgs) {
                        pkgList.add(pkg);
                    }
                }
            }
            return pkgList;
        }
    }
}
