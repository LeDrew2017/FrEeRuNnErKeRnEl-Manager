package com.freerunner.kernelmanager.models;

import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;
import com.google.gson.annotations.SerializedName;

import java.util.List;
import java.util.Map;

public class AppConfig {

    @SerializedName("export_version")
    private String exportVersion;

    @SerializedName("export_date")
    private String exportDate;

    @SerializedName("device_info")
    private DeviceInfo deviceInfo;

    @SerializedName("app_settings")
    private AppSettings appSettings;

    @SerializedName("cpu_settings")
    private CpuSettings cpuSettings;

    @SerializedName("gpu_settings")
    private GpuSettings gpuSettings;

    @SerializedName("memory_settings")
    private MemorySettings memorySettings;

    // Getters
    public String getExportVersion() { return exportVersion; }
    public String getExportDate() { return exportDate; }
    public DeviceInfo getDeviceInfo() { return deviceInfo; }
    public AppSettings getAppSettings() { return appSettings; }
    public CpuSettings getCpuSettings() { return cpuSettings; }
    public GpuSettings getGpuSettings() { return gpuSettings; }
    public MemorySettings getMemorySettings() { return memorySettings; }

    // Setters
    public void setExportVersion(String exportVersion) { this.exportVersion = exportVersion; }
    public void setExportDate(String exportDate) { this.exportDate = exportDate; }
    public void setDeviceInfo(DeviceInfo deviceInfo) { this.deviceInfo = deviceInfo; }
    public void setAppSettings(AppSettings appSettings) { this.appSettings = appSettings; }
    public void setCpuSettings(CpuSettings cpuSettings) { this.cpuSettings = cpuSettings; }
    public void setGpuSettings(GpuSettings gpuSettings) { this.gpuSettings = gpuSettings; }
    public void setMemorySettings(MemorySettings memorySettings) { this.memorySettings = memorySettings; }


    public static class DeviceInfo {
        @SerializedName("model")
        public String model;
        @SerializedName("codename")
        public String codename;
        @SerializedName("android_version")
        public String androidVersion;
        @SerializedName("kernel_version")
        public String kernelVersion;
    }

    public static class AppSettings {
        @SerializedName("apply_on_boot")
        public boolean applyOnBoot;
        @SerializedName("temperature_unit")
        public String temperatureUnit;
        @SerializedName("refresh_rate_ms")
        public int refreshRateMs;
        @SerializedName("logging_enabled")
        public boolean loggingEnabled;
        @SerializedName("selinux_mode")
        public String selinuxMode;
    }
}
