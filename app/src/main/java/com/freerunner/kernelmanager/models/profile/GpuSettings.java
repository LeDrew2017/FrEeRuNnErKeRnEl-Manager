package com.freerunner.kernelmanager.models.profile;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.Objects;

public class GpuSettings implements Parcelable {

    private final String governor;
    private final int max_freq;
    private final int min_freq;

    public GpuSettings(String governor, int max_freq, int min_freq) {
        this.governor = governor;
        this.max_freq = max_freq;
        this.min_freq = min_freq;
    }

    protected GpuSettings(Parcel in) {
        governor = in.readString();
        max_freq = in.readInt();
        min_freq = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(governor);
        dest.writeInt(max_freq);
        dest.writeInt(min_freq);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<GpuSettings> CREATOR = new Creator<GpuSettings>() {
        @Override
        public GpuSettings createFromParcel(Parcel in) {
            return new GpuSettings(in);
        }

        @Override
        public GpuSettings[] newArray(int size) {
            return new GpuSettings[size];
        }
    };

    public String getGovernor() {
        return governor;
    }

    public int getMax_freq() {
        return max_freq;
    }

    public int getMin_freq() {
        return min_freq;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GpuSettings that = (GpuSettings) o;
        return max_freq == that.max_freq &&
                min_freq == that.min_freq &&
                Objects.equals(governor, that.governor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(governor, max_freq, min_freq);
    }

    @NonNull
    @Override
    public String toString() {
        return "GpuSettings{" +
                "governor='" + governor + '\'' +
                ", max_freq=" + max_freq +
                ", min_freq=" + min_freq +
                '}';
    }
}
