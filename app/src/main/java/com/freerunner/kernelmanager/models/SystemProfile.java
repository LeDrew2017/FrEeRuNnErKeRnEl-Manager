package com.freerunner.kernelmanager.models;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;

import java.util.Objects;

public class SystemProfile implements Parcelable {

    public enum ProfileType {
        PERFORMANCE,
        BALANCED,
        BATTERY,
        GAMING,
        CUSTOM
    }

    private final String name;
    private final CpuSettings cpuSettings;
    private final GpuSettings gpuSettings;
    private final MemorySettings memorySettings;
    private final boolean applyOnBoot;
    private final ProfileType type;

    private SystemProfile(Builder builder) {
        this.name = builder.name;
        this.cpuSettings = builder.cpuSettings;
        this.gpuSettings = builder.gpuSettings;
        this.memorySettings = builder.memorySettings;
        this.applyOnBoot = builder.applyOnBoot;
        this.type = builder.type;
    }

    protected SystemProfile(Parcel in) {
        name = in.readString();
        cpuSettings = in.readParcelable(CpuSettings.class.getClassLoader());
        gpuSettings = in.readParcelable(GpuSettings.class.getClassLoader());
        memorySettings = in.readParcelable(MemorySettings.class.getClassLoader());
        applyOnBoot = in.readByte() != 0;
        type = (ProfileType) in.readSerializable();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(name);
        dest.writeParcelable(cpuSettings, flags);
        dest.writeParcelable(gpuSettings, flags);
        dest.writeParcelable(memorySettings, flags);
        dest.writeByte((byte) (applyOnBoot ? 1 : 0));
        dest.writeSerializable(type);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<SystemProfile> CREATOR = new Creator<SystemProfile>() {
        @Override
        public SystemProfile createFromParcel(Parcel in) {
            return new SystemProfile(in);
        }

        @Override
        public SystemProfile[] newArray(int size) {
            return new SystemProfile[size];
        }
    };

    public String getName() {
        return name;
    }

    public CpuSettings getCpuSettings() {
        return cpuSettings;
    }

    public GpuSettings getGpuSettings() {
        return gpuSettings;
    }

    public MemorySettings getMemorySettings() {
        return memorySettings;
    }

    public boolean isApplyOnBoot() {
        return applyOnBoot;
    }

    public ProfileType getType() {
        return type;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SystemProfile that = (SystemProfile) o;
        return applyOnBoot == that.applyOnBoot &&
                Objects.equals(name, that.name) &&
                Objects.equals(cpuSettings, that.cpuSettings) &&
                Objects.equals(gpuSettings, that.gpuSettings) &&
                Objects.equals(memorySettings, that.memorySettings) &&
                type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, cpuSettings, gpuSettings, memorySettings, applyOnBoot, type);
    }

    @NonNull
    @Override
    public String toString() {
        return "SystemProfile{" +
                "name='" + name + '\'' +
                ", type=" + type +
                ", applyOnBoot=" + applyOnBoot +
                '}';
    }

    public static class Builder {
        private String name;
        private CpuSettings cpuSettings;
        private GpuSettings gpuSettings;
        private MemorySettings memorySettings;
        private boolean applyOnBoot;
        private ProfileType type = ProfileType.CUSTOM;

        public Builder setName(String name) {
            this.name = name;
            return this;
        }

        public Builder setCpuSettings(CpuSettings cpuSettings) {
            this.cpuSettings = cpuSettings;
            return this;
        }

        public Builder setGpuSettings(GpuSettings gpuSettings) {
            this.gpuSettings = gpuSettings;
            return this;
        }

        public Builder setMemorySettings(MemorySettings memorySettings) {
            this.memorySettings = memorySettings;
            return this;
        }

        public Builder setApplyOnBoot(boolean applyOnBoot) {
            this.applyOnBoot = applyOnBoot;
            return this;
        }

        public Builder setType(ProfileType type) {
            this.type = type;
            return this;
        }

        public SystemProfile build() {
            return new SystemProfile(this);
        }
    }
}
