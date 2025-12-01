package com.freerunner.kernelmanager.fragments;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentThermalBinding;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ThermalFragment extends Fragment {

    private FragmentThermalBinding binding;
    private SysfsReader mSysfs;
    private RootUtils mRootUtils;
    private LogManager mLogManager;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private static final String THERMAL_ZONE_BASE = "/sys/class/thermal/thermal_zone";

    private static final int MAX_ZONES = 7;

    private final Map<Integer, TextView> mZoneTextViews = new HashMap<>();

    private LineChart mChart;
    private long mStartTime;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentThermalBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mSysfs = SysfsReader.getInstance();
        mRootUtils = RootUtils.getInstance();
        mLogManager = LogManager.getInstance();

        mChart = binding.thermalChart;
        mStartTime = System.currentTimeMillis();

        setupChart();
        loadStaticInfo();
        setupListeners();
    }

    private int getThemeColor(@AttrRes int attrId) {
        TypedValue typedValue = new TypedValue();
        if (requireContext().getTheme().resolveAttribute(attrId, typedValue, true)) {
            return typedValue.data;
        }
        return 0xFF000000;
    }

    private void setupChart() {
        mChart.getDescription().setEnabled(false);
        mChart.setTouchEnabled(false);
        mChart.setDragEnabled(false);
        mChart.setScaleEnabled(false);
        mChart.setDrawGridBackground(false);

        int chartTextColor = getThemeColor(com.google.android.material.R.attr.colorOnSurfaceVariant);

        XAxis xl = mChart.getXAxis();
        xl.setTextColor(chartTextColor);
        xl.setDrawGridLines(false);
        xl.setAvoidFirstLastClipping(true);
        xl.setEnabled(true);
        xl.setPosition(XAxis.XAxisPosition.BOTTOM);

        YAxis leftAxis = mChart.getAxisLeft();
        leftAxis.setTextColor(chartTextColor);
        leftAxis.setAxisMaximum(100f);
        leftAxis.setAxisMinimum(20f);
        leftAxis.setDrawGridLines(true);

        mChart.getAxisRight().setEnabled(false);
        mChart.getLegend().setEnabled(true);
        mChart.getLegend().setTextColor(chartTextColor);

        ArrayList<ILineDataSet> dataSets = new ArrayList<>();
            dataSets.add(createDataSet("CPU-BIG", getThemeColor(com.google.android.material.R.attr.colorPrimary)));
            dataSets.add(createDataSet("CPU-LITTLE", getThemeColor(com.google.android.material.R.attr.colorSecondary)));
            dataSets.add(createDataSet("GPU", getThemeColor(com.google.android.material.R.attr.colorSecondaryContainer)));
            dataSets.add(createDataSet("Battery", getThemeColor(com.google.android.material.R.attr.colorOnSurfaceVariant)));

        mChart.setData(new LineData(dataSets));
    }

    private LineDataSet createDataSet(String label, int color) {
        LineDataSet set = new LineDataSet(new ArrayList<>(), label);
        set.setAxisDependency(YAxis.AxisDependency.LEFT);
        set.setColor(color);
        set.setLineWidth(2f);
        set.setDrawCircles(false);
        set.setDrawValues(false);
        set.setMode(LineDataSet.Mode.CUBIC_BEZIER);
        return set;
    }

    private void addChartEntry(int zone0, int zone1, int zone2, int zone5) {
        if (binding == null || mChart == null) return;
        LineData data = mChart.getData();
        if (data == null || data.getDataSetCount() < 4) return;

        float time = (System.currentTimeMillis() - mStartTime) / 1000f;

        try {
            if (zone0 > -100) data.addEntry(new Entry(time, zone0), 0);
            if (zone1 > -100) data.addEntry(new Entry(time, zone1), 1);
            if (zone2 > -100) data.addEntry(new Entry(time, zone2), 2);
            if (zone5 > -100) data.addEntry(new Entry(time, zone5), 3);

            data.notifyDataChanged();
            mChart.notifyDataSetChanged();
            mChart.setVisibleXRangeMaximum(60);
            mChart.moveViewToX(data.getEntryCount());
        } catch (Exception e) {
            mLogManager.e("ThermalFragment", "Error adding chart entry", e);
        }
    }

    private void loadStaticInfo() {
        mExecutor.submit(() -> {
            for (int i = 0; i <= MAX_ZONES; i++) {
                String zonePath = THERMAL_ZONE_BASE + i;
                if (!mSysfs.sysfsExists(zonePath)) continue;

                String typePath = zonePath + "/type";
                String type = mSysfs.sysfsExists(typePath) ? mSysfs.readSysfs(typePath) : "unknown";
                if (type.isEmpty()) type = "unknown";

                final int zoneId = i;
                final String zoneType = type;

                mHandler.post(() -> {
                    if (!isAdded() || binding == null || getContext() == null) return;
                    TextView tv = new TextView(getContext());
                    tv.setId(View.generateViewId());
                    tv.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
                    tv.setText(String.format(Locale.US, "Zone %d (%s): --°C", zoneId, zoneType));
                    binding.layoutThermalZones.addView(tv);
                    mZoneTextViews.put(zoneId, tv);
                });
            }
        });
    }

    private void setupListeners() {
    }

    private final Runnable mUpdateRunnable = new Runnable() {
        int updateCounter = 0;

        @Override
        public void run() {
            if (!isAdded() || binding == null) return;

            mExecutor.submit(() -> {
                int[] temps = new int[MAX_ZONES + 1];
                Arrays.fill(temps, -100);
                for (int i = 0; i <= MAX_ZONES; i++) {
                     String path = THERMAL_ZONE_BASE + i + "/temp";
                     if (mSysfs.sysfsExists(path)) {
                         temps[i] = mSysfs.readSysfsInt(path, -100000) / 1000;
                     }
                }

                mHandler.post(() -> {
                    if (!isAdded() || binding == null) return;

                    if (temps[0] > -100) binding.textThermalSummaryBig.setText(getString(R.string.temp_cpu_big, temps[0])); else binding.textThermalSummaryBig.setText(getString(R.string.temp_cpu_big_na));
                    if (temps[1] > -100) binding.textThermalSummaryLittle.setText(getString(R.string.temp_cpu_little, temps[1])); else binding.textThermalSummaryLittle.setText(getString(R.string.temp_cpu_little_na));
                    if (temps[2] > -100) binding.textThermalSummaryGpu.setText(getString(R.string.temp_gpu, temps[2])); else binding.textThermalSummaryGpu.setText(getString(R.string.temp_gpu_na));
                    if (temps.length > 6 && temps[6] > -100) binding.textThermalSummaryBattery.setText(getString(R.string.temp_battery, temps[6])); else binding.textThermalSummaryBattery.setText(getString(R.string.temp_battery_na));

                    addChartEntry(temps[0], temps[1], temps[2], temps.length > 6 ? temps[6] : -100);

                    for (int i = 0; i <= MAX_ZONES; i++) {
                         TextView tv = mZoneTextViews.get(i);
                         if (tv != null && temps[i] > -100) {
                            String type = tv.getText().toString().split(":")[0];
                            tv.setText(String.format(Locale.US, "%s: %d°C", type, temps[i]));
                         }
                    }
                });
                updateCounter++;
            });

            mHandler.postDelayed(this, 1000);
        }
    };

    private void showToast(String message) {
        mHandler.post(() -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        mHandler.post(mUpdateRunnable);
    }

    @Override
    public void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mUpdateRunnable);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandler.removeCallbacks(mUpdateRunnable);
        binding = null;

        mExecutor.shutdown();
        try {
            if (!mExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                mExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
