package com.freerunner.kernelmanager.models.profile;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.Objects;

public class IoSchedulerSettings implements Parcelable {

    private final String scheduler;
    private final int read_ahead_kb;

    public IoSchedulerSettings(String scheduler, int read_ahead_kb) {
        this.scheduler = scheduler;
        this.read_ahead_kb = read_ahead_kb;
    }

    protected IoSchedulerSettings(Parcel in) {
        scheduler = in.readString();
        read_ahead_kb = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(scheduler);
        dest.writeInt(read_ahead_kb);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<IoSchedulerSettings> CREATOR = new Creator<IoSchedulerSettings>() {
        @Override
        public IoSchedulerSettings createFromParcel(Parcel in) {
            return new IoSchedulerSettings(in);
        }

        @Override
        public IoSchedulerSettings[] newArray(int size) {
            return new IoSchedulerSettings[size];
        }
    };

    public String getScheduler() {
        return scheduler;
    }

    public int getRead_ahead_kb() {
        return read_ahead_kb;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        IoSchedulerSettings that = (IoSchedulerSettings) o;
        return read_ahead_kb == that.read_ahead_kb &&
                Objects.equals(scheduler, that.scheduler);
    }

    @Override
    public int hashCode() {
        return Objects.hash(scheduler, read_ahead_kb);
    }

    @NonNull
    @Override
    public String toString() {
        return "IoSchedulerSettings{" +
                "scheduler='" + scheduler + '\'' +
                ", read_ahead_kb=" + read_ahead_kb +
                '}';
    }
}
