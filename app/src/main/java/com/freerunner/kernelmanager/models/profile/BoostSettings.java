package com.freerunner.kernelmanager.models.profile;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.Objects;

public class BoostSettings implements Parcelable {

    private final boolean touchboost_enabled;
    private final String input_boost_freq;
    private final int input_boost_ms;

    public BoostSettings(boolean touchboost_enabled, String input_boost_freq, int input_boost_ms) {
        this.touchboost_enabled = touchboost_enabled;
        this.input_boost_freq = input_boost_freq;
        this.input_boost_ms = input_boost_ms;
    }

    protected BoostSettings(Parcel in) {
        touchboost_enabled = in.readByte() != 0;
        input_boost_freq = in.readString();
        input_boost_ms = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeByte((byte) (touchboost_enabled ? 1 : 0));
        dest.writeString(input_boost_freq);
        dest.writeInt(input_boost_ms);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<BoostSettings> CREATOR = new Creator<BoostSettings>() {
        @Override
        public BoostSettings createFromParcel(Parcel in) {
            return new BoostSettings(in);
        }

        @Override
        public BoostSettings[] newArray(int size) {
            return new BoostSettings[size];
        }
    };

    public boolean isTouchboost_enabled() {
        return touchboost_enabled;
    }

    public String getInput_boost_freq() {
        return input_boost_freq;
    }

    public int getInput_boost_ms() {
        return input_boost_ms;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BoostSettings that = (BoostSettings) o;
        return touchboost_enabled == that.touchboost_enabled &&
                input_boost_ms == that.input_boost_ms &&
                Objects.equals(input_boost_freq, that.input_boost_freq);
    }

    @Override
    public int hashCode() {
        return Objects.hash(touchboost_enabled, input_boost_freq, input_boost_ms);
    }

    @NonNull
    @Override
    public String toString() {
        return "BoostSettings{" +
                "touchboost_enabled=" + touchboost_enabled +
                ", input_boost_ms=" + input_boost_ms +
                '}';
    }
}
