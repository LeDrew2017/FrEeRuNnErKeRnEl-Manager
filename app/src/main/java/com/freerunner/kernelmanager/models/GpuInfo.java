package com.freerunner.kernelmanager.models;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class GpuInfo implements Parcelable {

    private final int currentFrequency;
    private final int maxFrequency;
    private final int minFrequency;
    private final String currentGovernor;
    private final List<String> availableGovernors;
    private final List<Integer> availableFrequencies;
    private final int gpuUsagePercentage;
    private final String gpuModel;
    private final Map<String, Integer> devfreqSettings;

    private GpuInfo(Builder builder) {
        this.currentFrequency = builder.currentFrequency;
        this.maxFrequency = builder.maxFrequency;
        this.minFrequency = builder.minFrequency;
        this.currentGovernor = builder.currentGovernor;
        this.availableGovernors = builder.availableGovernors;
        this.availableFrequencies = builder.availableFrequencies;
        this.gpuUsagePercentage = builder.gpuUsagePercentage;
        this.gpuModel = builder.gpuModel;
        this.devfreqSettings = builder.devfreqSettings;
    }

    protected GpuInfo(Parcel in) {
        currentFrequency = in.readInt();
        maxFrequency = in.readInt();
        minFrequency = in.readInt();
        currentGovernor = in.readString();
        availableGovernors = in.createStringArrayList();
        availableFrequencies = new ArrayList<>();
        in.readList(availableFrequencies, Integer.class.getClassLoader());
        gpuUsagePercentage = in.readInt();
        gpuModel = in.readString();
        devfreqSettings = new HashMap<>();
        in.readMap(devfreqSettings, Map.class.getClassLoader());
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(currentFrequency);
        dest.writeInt(maxFrequency);
        dest.writeInt(minFrequency);
        dest.writeString(currentGovernor);
        dest.writeStringList(availableGovernors);
        dest.writeList(availableFrequencies);
        dest.writeInt(gpuUsagePercentage);
        dest.writeString(gpuModel);
        dest.writeMap(devfreqSettings);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<GpuInfo> CREATOR = new Creator<GpuInfo>() {
        @Override
        public GpuInfo createFromParcel(Parcel in) {
            return new GpuInfo(in);
        }

        @Override
        public GpuInfo[] newArray(int size) {
            return new GpuInfo[size];
        }
    };

    public int getCurrentFrequency() {
        return currentFrequency;
    }

    public int getMaxFrequency() {
        return maxFrequency;
    }

    public int getMinFrequency() {
        return minFrequency;
    }

    public String getCurrentGovernor() {
        return currentGovernor;
    }

    public List<String> getAvailableGovernors() {
        return availableGovernors;
    }

    public List<Integer> getAvailableFrequencies() {
        return availableFrequencies;
    }

    public int getGpuUsagePercentage() {
        return gpuUsagePercentage;
    }

    public String getGpuModel() {
        return gpuModel;
    }

    public Map<String, Integer> getDevfreqSettings() {
        return devfreqSettings;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GpuInfo gpuInfo = (GpuInfo) o;
        return currentFrequency == gpuInfo.currentFrequency &&
                maxFrequency == gpuInfo.maxFrequency &&
                minFrequency == gpuInfo.minFrequency &&
                gpuUsagePercentage == gpuInfo.gpuUsagePercentage &&
                Objects.equals(currentGovernor, gpuInfo.currentGovernor) &&
                Objects.equals(availableGovernors, gpuInfo.availableGovernors) &&
                Objects.equals(availableFrequencies, gpuInfo.availableFrequencies) &&
                Objects.equals(gpuModel, gpuInfo.gpuModel) &&
                Objects.equals(devfreqSettings, gpuInfo.devfreqSettings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(currentFrequency, maxFrequency, minFrequency, currentGovernor, availableGovernors, availableFrequencies, gpuUsagePercentage, gpuModel, devfreqSettings);
    }

    @NonNull
    @Override
    public String toString() {
        return "GpuInfo{" +
                "currentFrequency=" + currentFrequency +
                ", currentGovernor='" + currentGovernor + '\'' +
                ", gpuUsagePercentage=" + gpuUsagePercentage +
                ", gpuModel='" + gpuModel + '\'' +
                '}';
    }

    public static class Builder {
        private int currentFrequency;
        private int maxFrequency;
        private int minFrequency;
        private String currentGovernor;
        private List<String> availableGovernors = new ArrayList<>();
        private List<Integer> availableFrequencies = new ArrayList<>();
        private int gpuUsagePercentage;
        private String gpuModel;
        private Map<String, Integer> devfreqSettings = new HashMap<>();

        public Builder setCurrentFrequency(int currentFrequency) {
            this.currentFrequency = currentFrequency;
            return this;
        }

        public Builder setMaxFrequency(int maxFrequency) {
            this.maxFrequency = maxFrequency;
            return this;
        }

        public Builder setMinFrequency(int minFrequency) {
            this.minFrequency = minFrequency;
            return this;
        }

        public Builder setCurrentGovernor(String currentGovernor) {
            this.currentGovernor = currentGovernor;
            return this;
        }

        public Builder setAvailableGovernors(List<String> availableGovernors) {
            this.availableGovernors = availableGovernors;
            return this;
        }

        public Builder setAvailableFrequencies(List<Integer> availableFrequencies) {
            this.availableFrequencies = availableFrequencies;
            return this;
        }

        public Builder setGpuUsagePercentage(int gpuUsagePercentage) {
            this.gpuUsagePercentage = gpuUsagePercentage;
            return this;
        }

        public Builder setGpuModel(String gpuModel) {
            this.gpuModel = gpuModel;
            return this;
        }

        public Builder setDevfreqSettings(Map<String, Integer> devfreqSettings) {
            this.devfreqSettings = devfreqSettings;
            return this;
        }

        public GpuInfo build() {
            return new GpuInfo(this);
        }
    }
}
