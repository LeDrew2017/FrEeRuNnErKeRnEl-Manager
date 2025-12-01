package com.freerunner.kernelmanager.models.profile;

import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.Objects;

public class CpuSettings implements Parcelable {

    private final PolicySettings policy0;
    private final PolicySettings policy4;
    private final PolicySettings policy6;
    private final BoostSettings boost_settings;
    private final VoltageSettings voltage_settings;

    public CpuSettings(PolicySettings policy0, PolicySettings policy4, PolicySettings policy6, BoostSettings boost_settings, VoltageSettings voltage_settings) {
        this.policy0 = policy0;
        this.policy4 = policy4;
        this.policy6 = policy6;
        this.boost_settings = boost_settings;
        this.voltage_settings = voltage_settings;
    }

    protected CpuSettings(Parcel in) {
        policy0 = in.readParcelable(PolicySettings.class.getClassLoader());
        policy4 = in.readParcelable(PolicySettings.class.getClassLoader());
        policy6 = in.readParcelable(PolicySettings.class.getClassLoader());
        boost_settings = in.readParcelable(BoostSettings.class.getClassLoader());

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            voltage_settings = in.readParcelable(VoltageSettings.class.getClassLoader(), VoltageSettings.class);
        } else {
            voltage_settings = in.readParcelable(VoltageSettings.class.getClassLoader());
        }
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeParcelable(policy0, flags);
        dest.writeParcelable(policy4, flags);
        dest.writeParcelable(policy6, flags);
        dest.writeParcelable(boost_settings, flags);
        dest.writeParcelable(voltage_settings, flags);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<CpuSettings> CREATOR = new Creator<CpuSettings>() {
        @Override
        public CpuSettings createFromParcel(Parcel in) {
            return new CpuSettings(in);
        }

        @Override
        public CpuSettings[] newArray(int size) {
            return new CpuSettings[size];
        }
    };

    public PolicySettings getPolicy0() {
        return policy0;
    }

    public PolicySettings getPolicy4() {
        return policy4;
    }

    public PolicySettings getPolicy6() {
        return policy6;
    }

    public BoostSettings getBoost_settings() {
        return boost_settings;
    }

    public VoltageSettings getVoltage_settings() {
        return voltage_settings;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CpuSettings that = (CpuSettings) o;
        return Objects.equals(policy0, that.policy0) &&
                Objects.equals(policy4, that.policy4) &&
                Objects.equals(policy6, that.policy6) &&
                Objects.equals(boost_settings, that.boost_settings) &&
                Objects.equals(voltage_settings, that.voltage_settings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(policy0, policy4, policy6, boost_settings, voltage_settings);
    }

    @NonNull
    @Override
    public String toString() {
        return "CpuSettings{" +
                "policy0=" + policy0 +
                ", policy4=" + policy4 +
                ", policy6=" + policy6 +
                ", voltage_settings=" + voltage_settings +
                '}';
    }
}
