package com.freerunner.kernelmanager.fragments;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.TextView;
import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import android.os.Build;
import android.text.Html;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentDashboardBinding;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private SysfsReader mSysfs;
    private RootUtils mRootUtils;
    private PreferencesManager mPrefs;
    private LogManager mLogManager;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private Future<?> mUpdateTask;
    private String mPathGpuGov;
    private String mPathIoScheduler;

    private long mLastTotalCpuTime = 0;
    private long mLastIdleCpuTime = 0;

    private LineChart mCpuFrequencyChart;
    private LineChart mGpuFrequencyChart;
    private long mStartTime;

    private static final int REFRESH_RATE_FAST = 1000;
    private static final int REFRESH_RATE_SLOW = 2000;
    private static final int REFRESH_RATE_IDLE = 5000;
    private int mUpdateCounter = 0;

    private static final String PATH_GPU_BUSY = "/sys/kernel/gpu/gpu_busy";
    private static final String PATH_POLICY6_CUR = "/sys/devices/system/cpu/cpufreq/policy6/scaling_cur_freq";
    private static final String PATH_POLICY4_CUR = "/sys/devices/system/cpu/cpufreq/policy4/scaling_cur_freq";
    private static final String PATH_POLICY0_CUR = "/sys/devices/system/cpu/cpufreq/policy0/scaling_cur_freq";
    private static final String PATH_GPU_CLOCK = "/sys/kernel/gpu/gpu_clock";
    private static final String PATH_GPU_ALT_CLOCK1 = "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/cur_freq";
    private static final String PATH_GPU_ALT_CLOCK2 = "/sys/class/devfreq/devfreq0/cur_freq";
    private static final String PATH_GPU_TMU = "/sys/kernel/gpu/gpu_tmu";
    private static final String PATH_THERMAL_ZONE_TEMP_FORMAT = "/sys/class/thermal/thermal_zone%d/temp";
    private static final String PATH_CPUIDLE_FORMAT = "/sys/devices/system/cpu/cpu%d/cpuidle/state3/time";
    private static final String PATH_SELINUX_ENFORCE = "/sys/fs/selinux/enforce";

    private int mChartTextColor;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentDashboardBinding.bind(view);
        mSysfs = SysfsReader.getInstance();
        mRootUtils = RootUtils.getInstance();
        mLogManager = LogManager.getInstance();

        mChartTextColor = getThemeColor(com.google.android.material.R.attr.colorOnSurfaceVariant);

        mPrefs = PreferencesManager.getInstance(requireContext());
        findGpuGovPath();
        findBlockDeviceAndIoPath();

        if (binding.cardRam != null) {
            binding.cardRam.setVisibility(View.VISIBLE);
        }

        mCpuFrequencyChart = binding.cpuFrequencyChart;
        mGpuFrequencyChart = binding.gpuFrequencyChart;
        mStartTime = System.currentTimeMillis();
        setupCpuFrequencyChart();
        setupGpuFrequencyChart();
    }

    private int getThemeColor(@AttrRes int attrId) {
        TypedValue typedValue = new TypedValue();
        if (requireContext().getTheme().resolveAttribute(attrId, typedValue, true)) {
            return typedValue.data;
        }
        return 0xFF000000;
    }

    private void findGpuGovPath() {
        if (mSysfs.sysfsExists("/sys/kernel/gpu/gpu_governor")) {
            mPathGpuGov = "/sys/kernel/gpu/gpu_governor";
        } else if (mSysfs.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor")) {
            mPathGpuGov = "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor";
        } else if (mSysfs.sysfsExists("/sys/class/devfreq/devfreq0/governor")) {
            mPathGpuGov = "/sys/class/devfreq/devfreq0/governor";
        } else {
            mPathGpuGov = null;
        }
    }

    private void findBlockDeviceAndIoPath() {
        if (mPathIoScheduler != null) return;

        String[] blockDevices = {
            "/sys/block/sda",
            "/sys/block/sdb",
            "/sys/block/mmcblk0",
            "/sys/block/mmcblk1"
        };

        for (String device : blockDevices) {
            String schedulerPath = device + "/queue/scheduler";
            if (mSysfs.sysfsExists(schedulerPath)) {
                mPathIoScheduler = schedulerPath;
                return;
            }
        }
        mPathIoScheduler = null;
    }

    private void setupCpuFrequencyChart() {
        mCpuFrequencyChart.getDescription().setEnabled(false);
        mCpuFrequencyChart.setTouchEnabled(false);
        mCpuFrequencyChart.setDragEnabled(false);
        mCpuFrequencyChart.setScaleEnabled(false);
        mCpuFrequencyChart.setDrawGridBackground(false);

        XAxis xl = mCpuFrequencyChart.getXAxis();
        xl.setTextColor(mChartTextColor);
        xl.setDrawGridLines(false);
        xl.setAvoidFirstLastClipping(true);
        xl.setEnabled(true);
        xl.setPosition(XAxis.XAxisPosition.BOTTOM);

        YAxis leftAxis = mCpuFrequencyChart.getAxisLeft();
        leftAxis.setTextColor(mChartTextColor);
        leftAxis.setAxisMaximum(3000f);
        leftAxis.setAxisMinimum(0f);
        leftAxis.setDrawGridLines(true);

        mCpuFrequencyChart.getAxisRight().setEnabled(false);
        mCpuFrequencyChart.getLegend().setEnabled(true);
        mCpuFrequencyChart.getLegend().setTextColor(mChartTextColor);

        ArrayList<ILineDataSet> dataSets = new ArrayList<>();
        dataSets.add(createDataSet("PRIME", getThemeColor(com.google.android.material.R.attr.colorPrimary)));
        dataSets.add(createDataSet("BIG", getThemeColor(com.google.android.material.R.attr.colorSecondary)));
        dataSets.add(createDataSet("LITTLE", getThemeColor(com.google.android.material.R.attr.colorOnSurfaceVariant)));

        mCpuFrequencyChart.setData(new LineData(dataSets));
    }

    private void setupGpuFrequencyChart() {
        mGpuFrequencyChart.getDescription().setEnabled(false);
        mGpuFrequencyChart.setTouchEnabled(false);
        mGpuFrequencyChart.setDragEnabled(false);
        mGpuFrequencyChart.setScaleEnabled(false);
        mGpuFrequencyChart.setDrawGridBackground(false);

        XAxis xl = mGpuFrequencyChart.getXAxis();
        xl.setTextColor(mChartTextColor);
        xl.setDrawGridLines(false);
        xl.setAvoidFirstLastClipping(true);
        xl.setEnabled(true);
        xl.setPosition(XAxis.XAxisPosition.BOTTOM);

        YAxis leftAxis = mGpuFrequencyChart.getAxisLeft();
        leftAxis.setTextColor(mChartTextColor);
        leftAxis.setAxisMaximum(800f);
        leftAxis.setAxisMinimum(0f);
        leftAxis.setDrawGridLines(true);

        mGpuFrequencyChart.getAxisRight().setEnabled(false);
        mGpuFrequencyChart.getLegend().setEnabled(true);
        mGpuFrequencyChart.getLegend().setTextColor(mChartTextColor);

        ArrayList<ILineDataSet> dataSets = new ArrayList<>();
        dataSets.add(createDataSet("GPU", getThemeColor(com.google.android.material.R.attr.colorSecondary)));

        mGpuFrequencyChart.setData(new LineData(dataSets));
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

    private final Runnable mUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || binding == null) return;

            mUpdateTask = mExecutor.submit(() -> {
                final DashboardData data = new DashboardData();
                try {
                    data.isFastUpdate = (mUpdateCounter % (REFRESH_RATE_SLOW / REFRESH_RATE_FAST) == 0);
                    data.isIdleUpdate = (mUpdateCounter % (REFRESH_RATE_IDLE / REFRESH_RATE_FAST) == 0);

                    data.cpuUsage = getCpuUsage();

                    if (mSysfs.sysfsExists(PATH_GPU_BUSY)) {
                        String rawGpuUsage = mSysfs.readSysfs(PATH_GPU_BUSY).trim().replace("%", "");
                        try { data.gpuUsage = Integer.parseInt(rawGpuUsage); }
                        catch (NumberFormatException e) { data.gpuUsage = 0; }
                    } else { data.gpuUsage = 0; }

                    if (mSysfs.sysfsExists(PATH_POLICY6_CUR)) { data.freqPrime = mSysfs.readSysfsInt(PATH_POLICY6_CUR, 0) / 1000; }
                    else { data.freqPrime = 0; }
                    if (mSysfs.sysfsExists(PATH_POLICY4_CUR)) { data.freqBig = mSysfs.readSysfsInt(PATH_POLICY4_CUR, 0) / 1000; }
                    else { data.freqBig = 0; }
                    if (mSysfs.sysfsExists(PATH_POLICY0_CUR)) { data.freqLittle = mSysfs.readSysfsInt(PATH_POLICY0_CUR, 0) / 1000; }
                    else { data.freqLittle = 0; }

                    if (mSysfs.sysfsExists(PATH_GPU_CLOCK)) { data.freqGpu = mSysfs.readSysfsInt(PATH_GPU_CLOCK, 0) / 1000; }
                    else if (mSysfs.sysfsExists(PATH_GPU_ALT_CLOCK1)) { data.freqGpu = mSysfs.readSysfsInt(PATH_GPU_ALT_CLOCK1, 0) / 1000; }
                    else if (mSysfs.sysfsExists(PATH_GPU_ALT_CLOCK2)) { data.freqGpu = mSysfs.readSysfsInt(PATH_GPU_ALT_CLOCK2, 0) / 1000; }
                    else { data.freqGpu = 0; }

                    if (mPathIoScheduler != null && mSysfs.sysfsExists(mPathIoScheduler)) {
                        data.ioScheduler = extractCurrentAlgo(mSysfs.readSysfs(mPathIoScheduler));
                    }

                    data.ramInfo = getRamUsage();
                    data.tempGpu = readGpuTemperature();
                    String zone0Path = String.format(Locale.US, PATH_THERMAL_ZONE_TEMP_FORMAT, 0);
                    String zone1Path = String.format(Locale.US, PATH_THERMAL_ZONE_TEMP_FORMAT, 2);
                    String zone5Path = String.format(Locale.US, PATH_THERMAL_ZONE_TEMP_FORMAT, 6);
                    if (mSysfs.sysfsExists(zone0Path)) data.tempsZone[0] = mSysfs.readSysfsInt(zone0Path, -100000) / 1000;
                    if (mSysfs.sysfsExists(zone1Path)) data.tempsZone[1] = mSysfs.readSysfsInt(zone1Path, -100000) / 1000;
                    if (mSysfs.sysfsExists(zone5Path)) data.tempsZone[5] = mSysfs.readSysfsInt(zone5Path, -100000) / 1000;

                    if (data.isIdleUpdate) {
                        data.idleInfo = getIdleStats();
                        if (mSysfs.sysfsExists(PATH_SELINUX_ENFORCE)) {
                            String statusValue = mSysfs.readSysfs(PATH_SELINUX_ENFORCE).trim();
                            if ("1".equals(statusValue)) data.selinuxStatus = getString(R.string.selinux_enforcing);
                            else if ("0".equals(statusValue)) data.selinuxStatus = getString(R.string.selinux_permissive);
                            else data.selinuxStatus = getString(R.string.na);
                        } else { data.selinuxStatus = getString(R.string.na); }
                    }
                    mUpdateCounter++;
                } catch (Exception e) {

                }

                mHandler.post(() -> {
                    if (!isAdded() || binding == null) {
                        return;
                    }
                    updateUI(data);
                });
            });
            mHandler.postDelayed(this, REFRESH_RATE_FAST);
        }
    };

    private void addCpuFrequencyChartEntry(int freqPrime, int freqBig, int freqLittle) {
        if (binding == null || mCpuFrequencyChart == null) return;
        LineData data = mCpuFrequencyChart.getData();
        if (data == null || data.getDataSetCount() < 3) return;
        float time = (System.currentTimeMillis() - mStartTime) / 1000f;
        try {
            if (freqPrime > 0) data.addEntry(new Entry(time, freqPrime), 0);
            if (freqBig > 0) data.addEntry(new Entry(time, freqBig), 1);
            if (freqLittle > 0) data.addEntry(new Entry(time, freqLittle), 2);
            data.notifyDataChanged();
            mCpuFrequencyChart.notifyDataSetChanged();
            mCpuFrequencyChart.setVisibleXRangeMaximum(60);
            mCpuFrequencyChart.moveViewToX(data.getEntryCount());
        } catch (Exception e) {}
    }

    private void addGpuFrequencyChartEntry(int freqGpu) {
        if (binding == null || mGpuFrequencyChart == null) return;
        LineData data = mGpuFrequencyChart.getData();
        if (data == null || data.getDataSetCount() < 1) return;
        float time = (System.currentTimeMillis() - mStartTime) / 1000f;
        try {
            data.addEntry(new Entry(time, Math.max(0f, (float)freqGpu)), 0);
            data.notifyDataChanged();
            mGpuFrequencyChart.notifyDataSetChanged();
            mGpuFrequencyChart.setVisibleXRangeMaximum(60);
            mGpuFrequencyChart.moveViewToX(data.getEntryCount());
        } catch (Exception e) {}
    }

    private void updateUI(DashboardData data) {
        if (binding == null) return;

        binding.progressCpu.setProgressCompat(data.cpuUsage, true);
        binding.textCpuUsage.setText(String.format(Locale.US, "%d%%", data.cpuUsage));

        boolean gpuBusyExists = mSysfs.sysfsExists(PATH_GPU_BUSY);
        binding.progressGpu.setProgressCompat(data.gpuUsage, true);
        binding.textGpuUsage.setText(String.format(Locale.US, "%d%%", data.gpuUsage));
        binding.textGpuUsage.setVisibility(gpuBusyExists ? View.VISIBLE : View.INVISIBLE);
        binding.progressGpu.setVisibility(gpuBusyExists ? View.VISIBLE : View.INVISIBLE);

        addCpuFrequencyChartEntry(data.freqPrime, data.freqBig, data.freqLittle);
        addGpuFrequencyChartEntry(data.freqGpu);

        if (data.isFastUpdate) {
            if (data.ramInfo != null && data.ramInfo.total > 0) {
                binding.cardRam.setVisibility(View.VISIBLE);
                binding.progressRam.setProgressCompat(data.ramInfo.usagePercent, true);
                binding.textRamUsage.setText(String.format(Locale.US, "%d%%", data.ramInfo.usagePercent));
                binding.textRamDetail.setText(getString(R.string.ram_usage_details,
                    (double) data.ramInfo.used / (1024.0 * 1024.0 * 1024.0), (double) data.ramInfo.total / (1024.0 * 1024.0 * 1024.0)));
            } else {
                binding.cardRam.setVisibility(View.GONE);
            }

            if (data.tempsZone[0] > -100) binding.textTempCpuBig.setText(getString(R.string.temp_cpu_big, data.tempsZone[0])); else binding.textTempCpuBig.setText(getString(R.string.temp_cpu_big_na));
            if (data.tempsZone[1] > -100) binding.textTempCpuLittle.setText(getString(R.string.temp_cpu_little, data.tempsZone[1])); else binding.textTempCpuLittle.setText(getString(R.string.temp_cpu_little_na));
            if (data.tempGpu > -100) binding.textTempGpu.setText(getString(R.string.temp_gpu, data.tempGpu)); else binding.textTempGpu.setText(getString(R.string.temp_gpu_na));
            if (data.tempsZone[5] > -100) binding.textTempBattery.setText(getString(R.string.temp_battery, data.tempsZone[5])); else binding.textTempBattery.setText(getString(R.string.temp_battery_na));
        }

        if (data.isIdleUpdate) {
            if (data.idleInfo != null) {
                binding.cardIdleStats.setVisibility(data.idleInfo.supported ? View.VISIBLE : View.GONE);
                if (data.idleInfo.supported) {
                    binding.textDeepSleep.setText(getString(R.string.deep_sleep,
                        data.idleInfo.deepSleepPercent, data.idleInfo.deepSleepTime));
                    binding.textUptime.setText(getString(R.string.uptime, data.idleInfo.uptime));
                }
            } else {
                binding.cardIdleStats.setVisibility(View.GONE);
            }

            View cardIoSchedulerView = binding.getRoot().findViewById(R.id.card_io_scheduler);
            if (cardIoSchedulerView != null) {
                if (mPathIoScheduler != null && data.ioScheduler != null && !data.ioScheduler.equals("N/A") && !data.ioScheduler.isEmpty()) {
                    binding.textIoScheduler.setText(getString(R.string.io_scheduler_dashboard_label, data.ioScheduler));
                    cardIoSchedulerView.setVisibility(View.VISIBLE);
                } else {
                    cardIoSchedulerView.setVisibility(View.GONE);
                }
            }

            View cardSelinuxView = binding.getRoot().findViewById(R.id.card_selinux_status);
            if (cardSelinuxView != null) {
                if (data.selinuxStatus != null && !data.selinuxStatus.equals(getString(R.string.na))) {
                    binding.textSelinuxStatus.setText(getString(R.string.selinux_status_label, data.selinuxStatus));
                    cardSelinuxView.setVisibility(View.VISIBLE);
                } else {
                    cardSelinuxView.setVisibility(View.GONE);
                }
            }
        }
    }

    private void updateTempZoneText(TextView textView, String label, int temp) {
        if (temp > -100) {
            textView.setText(String.format(Locale.US, "%s: %d°C", label, temp));
            textView.setVisibility(View.VISIBLE);
        } else {
            textView.setVisibility(View.GONE);
        }
    }

    private int getCpuUsage() {
        String load = mRootUtils.readFromFile("/proc/stat");
        if (load.isEmpty()) return 0;
        try {
            String firstLine = load.split("\n")[0];
            String[] toks = firstLine.split(" +");
            if (toks.length < 8) return 0;
            long user = Long.parseLong(toks[1]);
            long nice = Long.parseLong(toks[2]);
            long system = Long.parseLong(toks[3]);
            long idleCpuTime = Long.parseLong(toks[4]);
            long iowait = Long.parseLong(toks[5]);
            long irq = Long.parseLong(toks[6]);
            long softirq = Long.parseLong(toks[7]);
            long totalCpuTime = user + nice + system + idleCpuTime + iowait + irq + softirq;
            if (mLastTotalCpuTime != 0) {
                long totalDelta = totalCpuTime - mLastTotalCpuTime;
                long idleDelta = idleCpuTime - mLastIdleCpuTime;
                if (totalDelta > 0) {
                    float usage = Math.max(0, Math.min(100, ((float) (totalDelta - idleDelta) / totalDelta) * 100));
                    mLastTotalCpuTime = totalCpuTime;
                    mLastIdleCpuTime = idleCpuTime;
                    return (int) usage;
                }
            }
            mLastTotalCpuTime = totalCpuTime;
            mLastIdleCpuTime = idleCpuTime;
            return 0;
        } catch (Exception e) { return 0; }
    }

    private int readGpuTemperature() {
        String tempStr = "";
        if (mSysfs.sysfsExists(PATH_GPU_TMU)) {
            tempStr = mSysfs.readSysfs(PATH_GPU_TMU);
            try { return (int) Float.parseFloat(tempStr.trim()); }
            catch (NumberFormatException | NullPointerException e) {}
        }
        String zone3Path = String.format(Locale.US, PATH_THERMAL_ZONE_TEMP_FORMAT, 3);
        if (mSysfs.sysfsExists(zone3Path)) {
            tempStr = mSysfs.readSysfs(zone3Path);
            try { return (int) (Float.parseFloat(tempStr.trim()) / 1000); }
            catch (NumberFormatException | NullPointerException e) { return -100; }
        }
        return -100;
    }

    private String extractCurrentAlgo(String line) {
        if (line == null || line.isEmpty()) return "";
        Matcher matcher = Pattern.compile("\\[(.*?)\\]").matcher(line);
        if (matcher.find() && matcher.groupCount() >= 1) { return matcher.group(1); }
        String[] parts = line.split(" ");
        return parts.length > 0 ? parts[0] : "";
    }

    private RamInfo getRamUsage() {
        Map<String, Long> memInfo = parseProcMeminfo();
        RamInfo ram = new RamInfo();
        ram.total = memInfo.getOrDefault("MemTotal", 0L);
        long memAvailable = memInfo.getOrDefault("MemAvailable", 0L);
        if (ram.total > 0 && memAvailable >= 0 && memAvailable <= ram.total) { ram.used = ram.total - memAvailable; }
        else { ram.used = 0; }
        ram.totalSwap = memInfo.getOrDefault("SwapTotal", 0L);
        ram.freeSwap = memInfo.getOrDefault("SwapFree", 0L);
        ram.cached = memInfo.getOrDefault("Cached", 0L);
        ram.buffers = memInfo.getOrDefault("Buffers", 0L);
        if (ram.total > 0) { ram.usagePercent = (int) Math.max(0, Math.min(100, ((double) ram.used / ram.total) * 100)); }
        else { ram.usagePercent = 0; }
        return ram;
    }

    private Map<String, Long> parseProcMeminfo() {
        Map<String, Long> map = new HashMap<>();
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader("/proc/meminfo"));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(":");
                if (parts.length == 2) {
                    try {
                        String key = parts[0].trim();
                        String valueStr = parts[1].trim().split(" ")[0];
                        if (!valueStr.isEmpty()) { map.put(key, Long.parseLong(valueStr) * 1024); }
                    } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {}
                }
            }
            reader.close();
        } catch (java.io.IOException e) {
            String memInfoContent = mRootUtils.readFromFile("/proc/meminfo");
            if (memInfoContent.isEmpty()) return map;
            String[] lines = memInfoContent.split("\n");
            for (String line : lines) {
                String[] parts = line.split(":");
                if (parts.length == 2) {
                    try {
                        String key = parts[0].trim();
                        String valueStr = parts[1].trim().split(" ")[0];
                        if (!valueStr.isEmpty()) { map.put(key, Long.parseLong(valueStr) * 1024); }
                    } catch (NumberFormatException | ArrayIndexOutOfBoundsException ex) {}
                }
            }
        }
        return map;
    }

    private IdleInfo getIdleStats() {
        IdleInfo idle = new IdleInfo();
        long totalDeepSleepTimeMicro = 0;
        boolean pathFound = false;
        for (int i = 0; i < 8; i++) {
            String path = String.format(Locale.US, PATH_CPUIDLE_FORMAT, i);
            if (mSysfs.sysfsExists(path)) {
                totalDeepSleepTimeMicro += mSysfs.readSysfsLong(path, 0L);
                pathFound = true;
            }
        }
        idle.supported = pathFound;
        if (!idle.supported) return idle;
        long totalDeepSleepTimeMs = totalDeepSleepTimeMicro / 1000;
        long uptimeMs = SystemClock.elapsedRealtime();
        if (uptimeMs > 0) { idle.deepSleepPercent = (int) Math.max(0, Math.min(100, ((double) totalDeepSleepTimeMs / uptimeMs) * 100)); }
        idle.deepSleepTime = formatDuration(totalDeepSleepTimeMs / 1000);
        idle.uptime = formatDuration(uptimeMs / 1000);
        return idle;
    }

    private String formatDuration(long seconds) {
        if (seconds < 0) return getString(R.string.na);
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        return String.format(Locale.US, "%dh %02dm", hours, minutes);
    }

    @Override
    public void onResume() {
        super.onResume();
        mHandler.postDelayed(mUpdateRunnable, 500);
    }

    @Override
    public void onPause() {
    super.onPause();
    mHandler.removeCallbacks(mUpdateRunnable);
    if (mUpdateTask != null) {
        mUpdateTask.cancel(true);
    }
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

    private static class DashboardData {
        int cpuUsage = 0;
        int gpuUsage = 0;
        int freqPrime = 0;
        int freqBig = 0;
        int freqLittle = 0;
        int freqGpu = 0;
        int tempGpu = -100;
        String ioScheduler = "N/A";
        String selinuxStatus = "N/A";
        int[] tempsZone = new int[6];
        RamInfo ramInfo;
        IdleInfo idleInfo;
        boolean isFastUpdate = false;
        boolean isIdleUpdate = false;

        DashboardData() {
            java.util.Arrays.fill(tempsZone, -100);
        }
    }

    private static class RamInfo {
        long total = 0;
        long used = 0;
        long totalSwap = 0;
        long freeSwap = 0;
        long cached = 0;
        long buffers = 0;
        int usagePercent = 0;
    }

    private static class IdleInfo {
        boolean supported = false;
        String deepSleepTime = "N/A";
        String uptime = "N/A";
        int deepSleepPercent = 0;
    }
}
