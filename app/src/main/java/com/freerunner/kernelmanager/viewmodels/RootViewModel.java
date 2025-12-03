package com.freerunner.kernelmanager.viewmodels;

import android.app.Application;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.freerunner.kernelmanager.managers.RootAccessManager;
import com.freerunner.kernelmanager.models.AppItem;
import com.freerunner.kernelmanager.utils.Natives;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RootViewModel extends AndroidViewModel {

    private static final String TAG = "RootViewModel";
    private final MutableLiveData<List<AppItem>> _appList = new MutableLiveData<>();
    public final LiveData<List<AppItem>> appList = _appList;

    private final MutableLiveData<Boolean> _isLoading = new MutableLiveData<>(true);
    public final LiveData<Boolean> isLoading = _isLoading;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private List<AppItem> fullList = new ArrayList<>();

    public RootViewModel(@NonNull Application application) {
        super(application);
    }

    public void loadApps() {
        _isLoading.setValue(true);
        RootAccessManager.getInstance().bind(getApplication());

        RootAccessManager.getInstance().loadApps(new RootAccessManager.AppLoadCallback() {
            @Override
            public void onAppsLoaded(List<RootAccessManager.AppInfo> apps) {
                mergeAndPostApps(apps);
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error loading root apps: " + error);
                _isLoading.postValue(false);
            }
        });
    }

    private void mergeAndPostApps(List<RootAccessManager.AppInfo> rootedApps) {
        executor.submit(() -> {
            PackageManager pm = getApplication().getPackageManager();
            List<ApplicationInfo> installed = pm.getInstalledApplications(PackageManager.GET_META_DATA);
            List<AppItem> result = new ArrayList<>();
            
            List<String> rootedPackages = new ArrayList<>();
            for (RootAccessManager.AppInfo info : rootedApps) {
                rootedPackages.add(info.packageName);
            }

            for (ApplicationInfo info : installed) {
                if ((info.flags & ApplicationInfo.FLAG_SYSTEM) == 0 || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                    boolean isRooted = rootedPackages.contains(info.packageName);
                    Drawable icon = info.loadIcon(pm);
                    String label = info.loadLabel(pm).toString();
                    
                    AppItem item = new AppItem(label, info.packageName, icon, isRooted);
                    
                    result.add(item);
                }
            }

            Collections.sort(result, (a, b) -> {
                if (a.isRooted() != b.isRooted()) return a.isRooted() ? -1 : 1;
                return a.getName().compareToIgnoreCase(b.getName());
            });

            fullList = new ArrayList<>(result);
            _appList.postValue(result);
            _isLoading.postValue(false);
        });
    }

    public void filterApps(String query) {
        executor.submit(() -> {
            if (query == null || query.isEmpty()) {
                _appList.postValue(new ArrayList<>(fullList));
                return;
            }

            List<AppItem> filtered = new ArrayList<>();
            String lower = query.toLowerCase();
            for (AppItem item : fullList) {
                if (item.getName().toLowerCase().contains(lower) || item.getPackageName().toLowerCase().contains(lower)) {
                    filtered.add(item);
                }
            }
            _appList.postValue(filtered);
        });
    }
    
    @Override
    protected void onCleared() {
        super.onCleared();
        RootAccessManager.getInstance().unbind(getApplication());
        executor.shutdown();
    }
}
