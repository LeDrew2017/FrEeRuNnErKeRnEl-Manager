package com.freerunner.kernelmanager;

import android.os.Bundle;
import java.util.List;

interface IKsuInterface {
    int getVersion();
    boolean isSuEnabled();
    boolean setSuEnabled(boolean enable);
    boolean isSafeMode();
    boolean isZygiskEnabled();
    
    Bundle getAppProfile(String packageName, int uid);
    boolean setAppProfile(in Bundle profileBundle);
    
    boolean setKernelUmountEnabled(boolean enabled);
    boolean isKernelUmountEnabled();
    
    boolean setSuLogEnabled(boolean enabled);
    boolean isSuLogEnabled();

    List<String> getAllowList();
}
