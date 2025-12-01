package com.freerunner.kernelmanager.models.profile;

import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.Objects;

public class MemorySettings implements Parcelable {

    private final int swappiness;
    private final String tcp_congestion_algo;
    private final IoSchedulerSettings io_scheduler;
    private final Integer dirty_ratio;
    private final Integer dirty_background_ratio;
    private final Integer vfs_cache_pressure;

    public MemorySettings(int swappiness, String tcp_congestion_algo, IoSchedulerSettings io_scheduler,
                          Integer dirty_ratio, Integer dirty_background_ratio, Integer vfs_cache_pressure) {
        this.swappiness = swappiness;
        this.tcp_congestion_algo = tcp_congestion_algo;
        this.io_scheduler = io_scheduler;
        this.dirty_ratio = dirty_ratio;
        this.dirty_background_ratio = dirty_background_ratio;
        this.vfs_cache_pressure = vfs_cache_pressure;
    }

    protected MemorySettings(Parcel in) {
        swappiness = in.readInt();
        tcp_congestion_algo = in.readString();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            io_scheduler = in.readParcelable(IoSchedulerSettings.class.getClassLoader(), IoSchedulerSettings.class);
        } else {
            io_scheduler = in.readParcelable(IoSchedulerSettings.class.getClassLoader());
        }
        int dr = in.readInt();
        dirty_ratio = dr == -1 ? null : dr;
        int dbr = in.readInt();
        dirty_background_ratio = dbr == -1 ? null : dbr;
        int vcp = in.readInt();
        vfs_cache_pressure = vcp == -1 ? null : vcp;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(swappiness);
        dest.writeString(tcp_congestion_algo);
        dest.writeParcelable(io_scheduler, flags);
        dest.writeInt(dirty_ratio == null ? -1 : dirty_ratio);
        dest.writeInt(dirty_background_ratio == null ? -1 : dirty_background_ratio);
        dest.writeInt(vfs_cache_pressure == null ? -1 : vfs_cache_pressure);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<MemorySettings> CREATOR = new Creator<MemorySettings>() {
        @Override
        public MemorySettings createFromParcel(Parcel in) {
            return new MemorySettings(in);
        }

        @Override
        public MemorySettings[] newArray(int size) {
            return new MemorySettings[size];
        }
    };

    public int getSwappiness() {
        return swappiness;
    }

    public String getTcp_congestion_algo() {
        return tcp_congestion_algo;
    }

    public IoSchedulerSettings getIo_scheduler() {
        return io_scheduler;
    }

    public Integer getDirty_ratio() {
        return dirty_ratio;
    }

    public Integer getDirty_background_ratio() {
        return dirty_background_ratio;
    }

    public Integer getVfs_cache_pressure() {
        return vfs_cache_pressure;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MemorySettings that = (MemorySettings) o;
        return swappiness == that.swappiness &&
                Objects.equals(tcp_congestion_algo, that.tcp_congestion_algo) &&
                Objects.equals(io_scheduler, that.io_scheduler) &&
                Objects.equals(dirty_ratio, that.dirty_ratio) &&
                Objects.equals(dirty_background_ratio, that.dirty_background_ratio) &&
                Objects.equals(vfs_cache_pressure, that.vfs_cache_pressure);
    }

    @Override
    public int hashCode() {
        return Objects.hash(swappiness, tcp_congestion_algo, io_scheduler, dirty_ratio, dirty_background_ratio, vfs_cache_pressure);
    }

    @NonNull
    @Override
    public String toString() {
        return "MemorySettings{" +
                "swappiness=" + swappiness +
                ", tcp_congestion_algo='" + tcp_congestion_algo + '\'' +
                '}';
    }
}
