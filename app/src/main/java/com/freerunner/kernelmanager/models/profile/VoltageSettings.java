package com.freerunner.kernelmanager.models.profile;

import android.os.Parcel;
import android.os.Parcelable;
import androidx.annotation.NonNull;

import java.util.Objects;

public class VoltageSettings implements Parcelable {

    private final int lit_margin_percent;
    private final int mid_margin_percent;
    private final int big_margin_percent;
    private final int g3d_margin_percent;
    private final int mif_margin_percent;
    private final int mfc_margin_percent;
    private final int npu_margin_percent;
    private final int aud_margin_percent;
    private final int cam_margin_percent;
    private final int cp_margin_percent;
    private final int disp_margin_percent;
    private final int fsys0_margin_percent;
    private final int int_margin_percent;
    private final int intcam_margin_percent;
    private final int iva_margin_percent;
    private final int score_margin_percent;

    public VoltageSettings(int lit, int mid, int big, int g3d, int mif, int mfc, int npu,
                           int aud, int cam, int cp, int disp, int fsys0, int intr,
                           int intcam, int iva, int score) {
        this.lit_margin_percent = lit;
        this.mid_margin_percent = mid;
        this.big_margin_percent = big;
        this.g3d_margin_percent = g3d;
        this.mif_margin_percent = mif;
        this.mfc_margin_percent = mfc;
        this.npu_margin_percent = npu;
        this.aud_margin_percent = aud;
        this.cam_margin_percent = cam;
        this.cp_margin_percent = cp;
        this.disp_margin_percent = disp;
        this.fsys0_margin_percent = fsys0;
        this.int_margin_percent = intr;
        this.intcam_margin_percent = intcam;
        this.iva_margin_percent = iva;
        this.score_margin_percent = score;
    }

    protected VoltageSettings(Parcel in) {
        lit_margin_percent = in.readInt();
        mid_margin_percent = in.readInt();
        big_margin_percent = in.readInt();
        g3d_margin_percent = in.readInt();
        mif_margin_percent = in.readInt();
        mfc_margin_percent = in.readInt();
        npu_margin_percent = in.readInt();
        aud_margin_percent = in.readInt();
        cam_margin_percent = in.readInt();
        cp_margin_percent = in.readInt();
        disp_margin_percent = in.readInt();
        fsys0_margin_percent = in.readInt();
        int_margin_percent = in.readInt();
        intcam_margin_percent = in.readInt();
        iva_margin_percent = in.readInt();
        score_margin_percent = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(lit_margin_percent);
        dest.writeInt(mid_margin_percent);
        dest.writeInt(big_margin_percent);
        dest.writeInt(g3d_margin_percent);
        dest.writeInt(mif_margin_percent);
        dest.writeInt(mfc_margin_percent);
        dest.writeInt(npu_margin_percent);
        dest.writeInt(aud_margin_percent);
        dest.writeInt(cam_margin_percent);
        dest.writeInt(cp_margin_percent);
        dest.writeInt(disp_margin_percent);
        dest.writeInt(fsys0_margin_percent);
        dest.writeInt(int_margin_percent);
        dest.writeInt(intcam_margin_percent);
        dest.writeInt(iva_margin_percent);
        dest.writeInt(score_margin_percent);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<VoltageSettings> CREATOR = new Creator<VoltageSettings>() {
        @Override
        public VoltageSettings createFromParcel(Parcel in) {
            return new VoltageSettings(in);
        }

        @Override
        public VoltageSettings[] newArray(int size) {
            return new VoltageSettings[size];
        }
    };

    public int getLit_margin_percent() { return lit_margin_percent; }
    public int getMid_margin_percent() { return mid_margin_percent; }
    public int getBig_margin_percent() { return big_margin_percent; }
    public int getG3d_margin_percent() { return g3d_margin_percent; }
    public int getMif_margin_percent() { return mif_margin_percent; }
    public int getMfc_margin_percent() { return mfc_margin_percent; }
    public int getNpu_margin_percent() { return npu_margin_percent; }
    public int getAud_margin_percent() { return aud_margin_percent; }
    public int getCam_margin_percent() { return cam_margin_percent; }
    public int getCp_margin_percent() { return cp_margin_percent; }
    public int getDisp_margin_percent() { return disp_margin_percent; }
    public int getFsys0_margin_percent() { return fsys0_margin_percent; }
    public int getInt_margin_percent() { return int_margin_percent; }
    public int getIntcam_margin_percent() { return intcam_margin_percent; }
    public int getIva_margin_percent() { return iva_margin_percent; }
    public int getScore_margin_percent() { return score_margin_percent; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        VoltageSettings that = (VoltageSettings) o;
        return lit_margin_percent == that.lit_margin_percent &&
                mid_margin_percent == that.mid_margin_percent &&
                big_margin_percent == that.big_margin_percent &&
                g3d_margin_percent == that.g3d_margin_percent &&
                mif_margin_percent == that.mif_margin_percent &&
                mfc_margin_percent == that.mfc_margin_percent &&
                npu_margin_percent == that.npu_margin_percent &&
                aud_margin_percent == that.aud_margin_percent &&
                cam_margin_percent == that.cam_margin_percent &&
                cp_margin_percent == that.cp_margin_percent &&
                disp_margin_percent == that.disp_margin_percent &&
                fsys0_margin_percent == that.fsys0_margin_percent &&
                int_margin_percent == that.int_margin_percent &&
                intcam_margin_percent == that.intcam_margin_percent &&
                iva_margin_percent == that.iva_margin_percent &&
                score_margin_percent == that.score_margin_percent;
    }

    @Override
    public int hashCode() {
        return Objects.hash(lit_margin_percent, mid_margin_percent, big_margin_percent,
                g3d_margin_percent, mif_margin_percent, mfc_margin_percent,
                npu_margin_percent, aud_margin_percent, cam_margin_percent,
                cp_margin_percent, disp_margin_percent, fsys0_margin_percent,
                int_margin_percent, intcam_margin_percent, iva_margin_percent,
                score_margin_percent);
    }

    @NonNull
    @Override
    public String toString() {
        return "VoltageSettings{" +
                "lit_margin_percent=" + lit_margin_percent +
                ", mid_margin_percent=" + mid_margin_percent +
                ", big_margin_percent=" + big_margin_percent +
                '}';
    }
}
