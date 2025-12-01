package com.freerunner.kernelmanager.models;

import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.IoSchedulerSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;
import com.freerunner.kernelmanager.models.profile.PolicySettings;

public class DefaultProfiles {

    public static SystemProfile getBatteryProfile() {
        KernelFrequencyManager freqs = KernelFrequencyManager.getInstance();

        PolicySettings p0_batt = new PolicySettings("schedutil", freqs.getPolicy0BatteryFreq(), freqs.getPolicy0MinFreq());
        PolicySettings p4_batt = new PolicySettings("schedutil", freqs.getPolicy4BatteryFreq(), freqs.getPolicy4MinFreq());
        PolicySettings p6_batt = new PolicySettings("schedutil", freqs.getPolicy6BatteryFreq(), freqs.getPolicy6MinFreq());
        CpuSettings cpu_batt = new CpuSettings(p0_batt, p4_batt, p6_batt, null, null);

        GpuSettings gpu_batt = new GpuSettings("Static", 0, 0);

        IoSchedulerSettings io_batt = new IoSchedulerSettings("cfq", -1);
        MemorySettings mem_batt = new MemorySettings(-1, "bic", io_batt, null, null, null);

        return new SystemProfile.Builder()
                .setName("Battery Saver")
                .setCpuSettings(cpu_batt)
                .setGpuSettings(gpu_batt)
                .setMemorySettings(mem_batt)
                .build();
    }

    public static SystemProfile getBalancedProfile() {
        KernelFrequencyManager freqs = KernelFrequencyManager.getInstance();

        PolicySettings p0_bal = new PolicySettings("helix_schedutil", freqs.getPolicy0MaxFreq(), freqs.getPolicy0MinFreq());
        PolicySettings p4_bal = new PolicySettings("helix_schedutil", freqs.getPolicy4MaxFreq(), freqs.getPolicy4MinFreq());
        PolicySettings p6_bal = new PolicySettings("helix_schedutil", freqs.getPolicy6MaxFreq(), freqs.getPolicy6MinFreq());
        CpuSettings cpu_bal = new CpuSettings(p0_bal, p4_bal, p6_bal, null, null);

        GpuSettings gpu_bal = new GpuSettings("Interactive", 0, 0);

        IoSchedulerSettings io_bal = new IoSchedulerSettings("cfq", -1);
        MemorySettings mem_batt = new MemorySettings(-1, "bic", io_bal, null, null, null);

        return new SystemProfile.Builder()
                .setName("Balanced")
                .setCpuSettings(cpu_bal)
                .setGpuSettings(gpu_bal)
                .setMemorySettings(mem_batt)
                .build();
    }

    public static SystemProfile getPerformanceProfile() {
        KernelFrequencyManager freqs = KernelFrequencyManager.getInstance();

        PolicySettings p0_perf = new PolicySettings("performance", freqs.getPolicy0MaxFreq(), freqs.getPolicy0MaxFreq());
        PolicySettings p4_perf = new PolicySettings("performance", freqs.getPolicy4MaxFreq(), freqs.getPolicy4MaxFreq());
        PolicySettings p6_perf = new PolicySettings("performance", freqs.getPolicy6MaxFreq(), freqs.getPolicy6MaxFreq());
        CpuSettings cpu_perf = new CpuSettings(p0_perf, p4_perf, p6_perf, null, null);

        GpuSettings gpu_perf = new GpuSettings("Booster", 0, 0);

        IoSchedulerSettings io_perf = new IoSchedulerSettings("deadline", -1);
        MemorySettings mem_perf = new MemorySettings(-1, "bic", io_perf, null, null, null);

        return new SystemProfile.Builder()
                .setName("Performance")
                .setCpuSettings(cpu_perf)
                .setGpuSettings(gpu_perf)
                .setMemorySettings(mem_perf)
                .build();
    }
}
