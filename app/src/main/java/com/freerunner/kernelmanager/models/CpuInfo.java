package com.freerunner.kernelmanager.models;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class CpuInfo implements Parcelable {

    private final int coreCount;
    private final List<Integer> currentFrequencies;
    private final List<Integer> maxFrequencies;
    private final List<Integer> minFrequencies;
    private final List<String> availableGovernors;
    private final String currentGovernor;
    private final Map<Integer, List<Integer>> availableFrequenciesByPolicy;
    private final int cpuUsagePercentage;
    private final Map<String, String> boostParameters;

    private CpuInfo(Builder builder) {
        this.coreCount = builder.coreCount;
        this.currentFrequencies = builder.currentFrequencies;
        this.maxFrequencies = builder.maxFrequencies;
        this.minFrequencies = builder.minFrequencies;
        this.availableGovernors = builder.availableGovernors;
        this.currentGovernor = builder.currentGovernor;
        this.availableFrequenciesByPolicy = builder.availableFrequenciesByPolicy;
        this.cpuUsagePercentage = builder.cpuUsagePercentage;
        this.boostParameters = builder.boostParameters;
    }

    protected CpuInfo(Parcel in) {
        coreCount = in.readInt();
        currentFrequencies = new ArrayList<>();
        in.readList(currentFrequencies, Integer.class.getClassLoader());
        maxFrequencies = new ArrayList<>();
        in.readList(maxFrequencies, Integer.class.getClassLoader());
        minFrequencies = new ArrayList<>();
        in.readList(minFrequencies, Integer.class.getClassLoader());
        availableGovernors = in.createStringArrayList();
        currentGovernor = in.readString();
        availableFrequenciesByPolicy = new HashMap<>();
        in.readMap(availableFrequenciesByPolicy, Map.class.getClassLoader());
        cpuUsagePercentage = in.readInt();
        boostParameters = new HashMap<>();
        in.readMap(boostParameters, Map.class.getClassLoader());
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(coreCount);
        dest.writeList(currentFrequencies);
        dest.writeList(maxFrequencies);
        dest.writeList(minFrequencies);
        dest.writeStringList(availableGovernors);
        dest.writeString(currentGovernor);
        dest.writeMap(availableFrequenciesByPolicy);
        dest.writeInt(cpuUsagePercentage);
        dest.writeMap(boostParameters);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<CpuInfo> CREATOR = new Creator<CpuInfo>() {
        @Override
        public CpuInfo createFromParcel(Parcel in) {
            return new CpuInfo(in);
        }

        @Override
        public CpuInfo[] newArray(int size) {
            return new CpuInfo[size];
        }
    };

    public int getCoreCount() {
        return coreCount;
    }

    public List<Integer> getCurrentFrequencies() {
        return currentFrequencies;
    }

    public List<Integer> getMaxFrequencies() {
        return maxFrequencies;
    }

    public List<Integer> getMinFrequencies() {
        return minFrequencies;
    }

    public List<String> getAvailableGovernors() {
        return availableGovernors;
    }

    public String getCurrentGovernor() {
        return currentGovernor;
    }

    public Map<Integer, List<Integer>> getAvailableFrequenciesByPolicy() {
        return availableFrequenciesByPolicy;
    }

    public int getCpuUsagePercentage() {
        return cpuUsagePercentage;
    }

    public Map<String, String> getBoostParameters() {
        return boostParameters;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CpuInfo cpuInfo = (CpuInfo) o;
        return coreCount == cpuInfo.coreCount &&
                cpuUsagePercentage == cpuInfo.cpuUsagePercentage &&
                Objects.equals(currentFrequencies, cpuInfo.currentFrequencies) &&
                Objects.equals(maxFrequencies, cpuInfo.maxFrequencies) &&
                Objects.equals(minFrequencies, cpuInfo.minFrequencies) &&
                Objects.equals(availableGovernors, cpuInfo.availableGovernors) &&
                Objects.equals(currentGovernor, cpuInfo.currentGovernor) &&
                Objects.equals(availableFrequenciesByPolicy, cpuInfo.availableFrequenciesByPolicy) &&
                Objects.equals(boostParameters, cpuInfo.boostParameters);
    }

    @Override
    public int hashCode() {
        return Objects.hash(coreCount, currentFrequencies, maxFrequencies, minFrequencies, availableGovernors, currentGovernor, availableFrequenciesByPolicy, cpuUsagePercentage, boostParameters);
    }

    @NonNull
    @Override
    public String toString() {
        return "CpuInfo{" +
                "coreCount=" + coreCount +
                ", currentGovernor='" + currentGovernor + '\'' +
                ", cpuUsagePercentage=" + cpuUsagePercentage +
                '}';
    }

    public static class Builder {
        private int coreCount;
        private List<Integer> currentFrequencies = new ArrayList<>();
        private List<Integer> maxFrequencies = new ArrayList<>();
        private List<Integer> minFrequencies = new ArrayList<>();
        private List<String> availableGovernors = new ArrayList<>();
        private String currentGovernor;
        private Map<Integer, List<Integer>> availableFrequenciesByPolicy = new HashMap<>();
        private int cpuUsagePercentage;
        private Map<String, String> boostParameters = new HashMap<>();

        public Builder setCoreCount(int coreCount) {
            this.coreCount = coreCount;
            return this;
        }

        public Builder setCurrentFrequencies(List<Integer> currentFrequencies) {
            this.currentFrequencies = currentFrequencies;
            return this;
        }

        public Builder setMaxFrequencies(List<Integer> maxFrequencies) {
            this.maxFrequencies = maxFrequencies;
            return this;
        }

        public Builder setMinFrequencies(List<Integer> minFrequencies) {
            this.minFrequencies = minFrequencies;
            return this;
        }

        public Builder setAvailableGovernors(List<String> availableGovernors) {
            this.availableGovernors = availableGovernors;
            return this;
        }

        public Builder setCurrentGovernor(String currentGovernor) {
            this.currentGovernor = currentGovernor;
            return this;
        }

        public Builder setAvailableFrequenciesByPolicy(Map<Integer, List<Integer>> availableFrequenciesByPolicy) {
            this.availableFrequenciesByPolicy = availableFrequenciesByPolicy;
            return this;
        }

        public Builder setCpuUsagePercentage(int cpuUsagePercentage) {
            this.cpuUsagePercentage = cpuUsagePercentage;
            return this;
        }

        public Builder setBoostParameters(Map<String, String> boostParameters) {
            this.boostParameters = boostParameters;
            return this;
        }

        public CpuInfo build() {
            return new CpuInfo(this);
        }
    }
}
