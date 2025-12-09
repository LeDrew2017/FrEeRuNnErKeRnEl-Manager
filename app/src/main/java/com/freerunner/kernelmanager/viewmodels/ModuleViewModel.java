package com.freerunner.kernelmanager.viewmodels;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.freerunner.kernelmanager.managers.ModuleManager;
import com.freerunner.kernelmanager.managers.ModuleManager.ModuleInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ModuleViewModel extends AndroidViewModel {

    private final MutableLiveData<List<ModuleInfo>> _modules = new MutableLiveData<>();
    public final LiveData<List<ModuleInfo>> modules = _modules;

    private final MutableLiveData<Boolean> _isLoading = new MutableLiveData<>(false);
    public final LiveData<Boolean> isLoading = _isLoading;
    
    private final MutableLiveData<String> _statusMessage = new MutableLiveData<>();
    public final LiveData<String> statusMessage = _statusMessage;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public ModuleViewModel(@NonNull Application application) {
        super(application);
    }

    public void loadModules() {
        _isLoading.setValue(true);
        executor.submit(() -> {
            List<ModuleInfo> result = ModuleManager.getInstance().getModules();
            _modules.postValue(result);
            _isLoading.postValue(false);
        });
    }

    public void toggleModule(ModuleInfo module, boolean enable) {
        executor.submit(() -> {
            boolean success = ModuleManager.getInstance().toggleModule(module.id, enable);
            if (success) {
                loadModules();
            } else {
                _statusMessage.postValue("Failed to toggle " + module.name);
            }
        });
    }

    public void toggleRemoval(ModuleInfo module) {
        executor.submit(() -> {
            boolean shouldRemove = !module.toBeRemoved;
            boolean success = ModuleManager.getInstance().markForRemoval(module.id, shouldRemove);
            
            if (success) {
                loadModules();
                String msg = shouldRemove ? "Marked for removal on next reboot" : "Removal cancelled";
                _statusMessage.postValue(msg);
            } else {
                _statusMessage.postValue("Failed to update module state");
            }
        });
    }

    public void installModule(String zipPath) {
        _isLoading.postValue(true);
        executor.submit(() -> {
            boolean success = ModuleManager.getInstance().installModule(zipPath);
            _isLoading.postValue(false);
            if (success) {
                _statusMessage.postValue("Module installed. Please reboot.");
                loadModules();
            } else {
                _statusMessage.postValue("Installation failed");
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdown();
    }
}
