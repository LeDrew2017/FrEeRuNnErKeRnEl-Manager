package com.freerunner.kernelmanager.models;

import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.SysfsReader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class KernelFrequencyManager {

    private static final String TAG = "KernelFrequencyManager";

    private static final String POLICY0_FREQS_PATH = "/sys/devices/system/cpu/cpufreq/policy0/scaling_available_frequencies";
    private static final String POLICY4_FREQS_PATH = "/sys/devices/system/cpu/cpufreq/policy4/scaling_available_frequencies";
    private static final String POLICY6_FREQS_PATH = "/sys/devices/system/cpu/cpufreq/policy6/scaling_available_frequencies";

    private final List<Integer> policy0Freqs = new ArrayList<>();
    private final List<Integer> policy4Freqs = new ArrayList<>();
    private final List<Integer> policy6Freqs = new ArrayList<>();

    private static final int DEFAULT_P0_MAX = 1950000;
    private static final int DEFAULT_P0_MIN = 442000;
    private static final int DEFAULT_P4_MAX = 2314000;
    private static final int DEFAULT_P4_MIN = 507000;
    private static final int DEFAULT_P6_MAX = 2530000;
    private static final int DEFAULT_P6_MIN = 356000;
    
    private static final int DEFAULT_P0_BATT = 1248000;
    private static final int DEFAULT_P4_BATT = 1560000;
    private static final int DEFAULT_P6_BATT = 1664000;

    private static KernelFrequencyManager sInstance;

    private KernelFrequencyManager() {
        SysfsReader sysfs = SysfsReader.getInstance();
        
        policy0Freqs.addAll(parseFrequencies(sysfs.readSysfs(POLICY0_FREQS_PATH)));
        policy4Freqs.addAll(parseFrequencies(sysfs.readSysfs(POLICY4_FREQS_PATH)));
        policy6Freqs.addAll(parseFrequencies(sysfs.readSysfs(POLICY6_FREQS_PATH)));
    }

    public static synchronized KernelFrequencyManager getInstance() {
        if (sInstance == null) {
            sInstance = new KernelFrequencyManager();
        }
        return sInstance;
    }

    private List<Integer> parseFrequencies(String freqString) {
        List<Integer> freqs = new ArrayList<>();
        if (freqString == null || freqString.isEmpty()) {
            return freqs;
        }
        
        try {
            String[] parts = freqString.split(" ");
            for (String part : parts) {
                if (part != null && !part.trim().isEmpty()) {
                    freqs.add(Integer.parseInt(part.trim()));
                }
            }
            Collections.sort(freqs);
        } catch (NumberFormatException e) {
            LogManager.getInstance().e(TAG, "Failed to parse frequency string: " + freqString, e);
            freqs.clear();
        }
        return freqs;
    }

    public int getPolicy0MaxFreq() {
        if (!policy0Freqs.isEmpty()) {
            return policy0Freqs.get(policy0Freqs.size() - 1);
        }
        return DEFAULT_P0_MAX;
    }

    public int getPolicy0MinFreq() {
        if (!policy0Freqs.isEmpty()) {
            return policy0Freqs.get(0);
        }
        return DEFAULT_P0_MIN;
    }

    public int getPolicy4MaxFreq() {
        if (!policy4Freqs.isEmpty()) {
            return policy4Freqs.get(policy4Freqs.size() - 1);
        }
        return DEFAULT_P4_MAX;
    }

    public int getPolicy4MinFreq() {
        if (!policy4Freqs.isEmpty()) {
            return policy4Freqs.get(0);
        }
        return DEFAULT_P4_MIN;
    }

    public int getPolicy6MaxFreq() {
        if (!policy6Freqs.isEmpty()) {
            return policy6Freqs.get(policy6Freqs.size() - 1);
        }
        return DEFAULT_P6_MAX;
    }

    public int getPolicy6MinFreq() {
        if (!policy6Freqs.isEmpty()) {
            return policy6Freqs.get(0);
        }
        return DEFAULT_P6_MIN;
    }

    public int getPolicy0BatteryFreq() {
        if (policy0Freqs.isEmpty()) {
            return DEFAULT_P0_BATT;
        }
        if (policy0Freqs.size() <= 3) {
            return policy0Freqs.get(0);
        }
        int index = (int) (policy0Freqs.size() * 0.4);
        return policy0Freqs.get(index);
    }

    public int getPolicy4BatteryFreq() {
        if (policy4Freqs.isEmpty()) {
            return DEFAULT_P4_BATT;
        }
        if (policy4Freqs.size() <= 3) {
            return policy4Freqs.get(0);
        }
        int index = (int) (policy4Freqs.size() * 0.4);
        return policy4Freqs.get(index);
    }

    public int getPolicy6BatteryFreq() {
        if (policy6Freqs.isEmpty()) {
            return DEFAULT_P6_BATT;
        }
        if (policy6Freqs.size() <= 3) {
            return policy6Freqs.get(0);
        }
        int index = (int) (policy6Freqs.size() * 0.4);
        return policy6Freqs.get(index);
    }
}
