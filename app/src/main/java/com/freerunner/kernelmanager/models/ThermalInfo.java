package com.freerunner.kernelmanager.models;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ThermalInfo implements Parcelable {

    private final Map<String, Integer> thermalZones;
    private final Map<String, String> thermalZoneTypes;
    private final Map<String, Integer> tripPoints;
    private final List<CoolingDevice> coolingDevices;

    private ThermalInfo(Builder builder) {
        this.thermalZones = builder.thermalZones;
        this.thermalZoneTypes = builder.thermalZoneTypes;
        this.tripPoints = builder.tripPoints;
        this.coolingDevices = builder.coolingDevices;
    }

    protected ThermalInfo(Parcel in) {
        thermalZones = new HashMap<>();
        in.readMap(thermalZones, Map.class.getClassLoader());
        thermalZoneTypes = new HashMap<>();
        in.readMap(thermalZoneTypes, Map.class.getClassLoader());
        tripPoints = new HashMap<>();
        in.readMap(tripPoints, Map.class.getClassLoader());
        coolingDevices = in.createTypedArrayList(CoolingDevice.CREATOR);
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeMap(thermalZones);
        dest.writeMap(thermalZoneTypes);
        dest.writeMap(tripPoints);
        dest.writeTypedList(coolingDevices);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<ThermalInfo> CREATOR = new Creator<ThermalInfo>() {
        @Override
        public ThermalInfo createFromParcel(Parcel in) {
            return new ThermalInfo(in);
        }

        @Override
        public ThermalInfo[] newArray(int size) {
            return new ThermalInfo[size];
        }
    };

    public Map<String, Integer> getThermalZones() {
        return thermalZones;
    }

    public Map<String, String> getThermalZoneTypes() {
        return thermalZoneTypes;
    }

    public Map<String, Integer> getTripPoints() {
        return tripPoints;
    }

    public List<CoolingDevice> getCoolingDevices() {
        return coolingDevices;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ThermalInfo that = (ThermalInfo) o;
        return Objects.equals(thermalZones, that.thermalZones) &&
                Objects.equals(thermalZoneTypes, that.thermalZoneTypes) &&
                Objects.equals(tripPoints, that.tripPoints) &&
                Objects.equals(coolingDevices, that.coolingDevices);
    }

    @Override
    public int hashCode() {
        return Objects.hash(thermalZones, thermalZoneTypes, tripPoints, coolingDevices);
    }

    @NonNull
    @Override
    public String toString() {
        return "ThermalInfo{" +
                "thermalZones=" + thermalZones.size() +
                ", coolingDevices=" + coolingDevices.size() +
                '}';
    }

    public static class CoolingDevice implements Parcelable {
        private final String type;
        private final int maxState;
        private final int currentState;

        public CoolingDevice(String type, int maxState, int currentState) {
            this.type = type;
            this.maxState = maxState;
            this.currentState = currentState;
        }

        protected CoolingDevice(Parcel in) {
            type = in.readString();
            maxState = in.readInt();
            currentState = in.readInt();
        }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            dest.writeString(type);
            dest.writeInt(maxState);
            dest.writeInt(currentState);
        }

        @Override
        public int describeContents() {
            return 0;
        }

        public static final Creator<CoolingDevice> CREATOR = new Creator<CoolingDevice>() {
            @Override
            public CoolingDevice createFromParcel(Parcel in) {
                return new CoolingDevice(in);
            }

            @Override
            public CoolingDevice[] newArray(int size) {
                return new CoolingDevice[size];
            }
        };

        public String getType() {
            return type;
        }

        public int getMaxState() {
            return maxState;
        }

        public int getCurrentState() {
            return currentState;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            CoolingDevice that = (CoolingDevice) o;
            return maxState == that.maxState &&
                    currentState == that.currentState &&
                    Objects.equals(type, that.type);
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, maxState, currentState);
        }
    }

    public static class Builder {
        private Map<String, Integer> thermalZones = new HashMap<>();
        private Map<String, String> thermalZoneTypes = new HashMap<>();
        private Map<String, Integer> tripPoints = new HashMap<>();
        private List<CoolingDevice> coolingDevices = new ArrayList<>();

        public Builder setThermalZones(Map<String, Integer> thermalZones) {
            this.thermalZones = thermalZones;
            return this;
        }

        public Builder setThermalZoneTypes(Map<String, String> thermalZoneTypes) {
            this.thermalZoneTypes = thermalZoneTypes;
            return this;
        }

        public Builder setTripPoints(Map<String, Integer> tripPoints) {
            this.tripPoints = tripPoints;
            return this;
        }

        public Builder setCoolingDevices(List<CoolingDevice> coolingDevices) {
            this.coolingDevices = coolingDevices;
            return this;
        }

        public ThermalInfo build() {
            return new ThermalInfo(this);
        }
    }
}
