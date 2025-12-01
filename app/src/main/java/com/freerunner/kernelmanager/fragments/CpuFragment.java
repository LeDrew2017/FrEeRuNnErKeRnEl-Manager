package com.freerunner.kernelmanager.fragments;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentCpuBinding;
import com.freerunner.kernelmanager.databinding.IncludeCoreControlBinding;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CpuFragment extends Fragment {

    private FragmentCpuBinding binding;
    private SysfsReader mSysfs;
    private RootUtils mRootUtils;
    private LogManager mLogManager;
    private final ExecutorService mExecutor = Executors.newCachedThreadPool();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private final List<Integer> mFreqsLittle = new ArrayList<>();
    private final List<Integer> mFreqsBig = new ArrayList<>();
    private final List<Integer> mFreqsPrime = new ArrayList<>();

    private final IncludeCoreControlBinding[] mCoreBindings = new IncludeCoreControlBinding[8];

    private final Map<String, String> mAvailableVoltageControls = new HashMap<>();
    private final Map<String, Integer> mPendingVoltageChanges = new HashMap<>();

    private BroadcastReceiver mScreenStateReceiver;
    private boolean mIsReceiverRegistered = false;

    private int mUserSelectedMinFreqLittle = -1;
    private int mSafeMinFreqLittle = 0;
    private String mUserSelectedGovLittle = null;

    private int mUserSelectedMinFreqBig = -1;
    private int mSafeMinFreqBig = 0;
    private String mUserSelectedGovBig = null;

    private int mUserSelectedMinFreqPrime = -1;
    private int mSafeMinFreqPrime = 0;
    private String mUserSelectedGovPrime = null;

    private String mSafeGov = "schedutil";

    public static final String POLICY0_PATH = "/sys/devices/system/cpu/cpufreq/policy0";
    public static final String POLICY4_PATH = "/sys/devices/system/cpu/cpufreq/policy4";
    public static final String POLICY6_PATH = "/sys/devices/system/cpu/cpufreq/policy6";
    public static final String BOOST_PATH = "/sys/module/cpu_boost/parameters";
    public static final String CPU_ONLINE_PATH_FORMAT = "/sys/devices/system/cpu/cpu%d/online";
    public static final String CPU_CUR_FREQ_PATH_FORMAT = "/sys/devices/system/cpu/cpu%d/cpufreq/scaling_cur_freq";

    public static final String VOLTAGE_BASE_PATH = "/sys/power/percent_margin/";
    public static final String[] VOLTAGE_PATHS = {
        VOLTAGE_BASE_PATH + "lit_margin_percent",
        VOLTAGE_BASE_PATH + "mid_margin_percent",
        VOLTAGE_BASE_PATH + "big_margin_percent",
        VOLTAGE_BASE_PATH + "g3d_margin_percent",
        VOLTAGE_BASE_PATH + "mif_margin_percent",
        VOLTAGE_BASE_PATH + "mfc_margin_percent",
        VOLTAGE_BASE_PATH + "npu_margin_percent",
        VOLTAGE_BASE_PATH + "aud_margin_percent",
        VOLTAGE_BASE_PATH + "cam_margin_percent",
        VOLTAGE_BASE_PATH + "cp_margin_percent",
        VOLTAGE_BASE_PATH + "disp_margin_percent",
        VOLTAGE_BASE_PATH + "fsys0_margin_percent",
        VOLTAGE_BASE_PATH + "int_margin_percent",
        VOLTAGE_BASE_PATH + "intcam_margin_percent",
        VOLTAGE_BASE_PATH + "iva_margin_percent",
        VOLTAGE_BASE_PATH + "score_margin_percent"
    };

    private static final String[] VOLTAGE_LABELS = {
        "Little Voltage Margin Percent",
        "Middle Voltage Margin Percent",
        "Big Voltage Margin Percent",
        "Gpu Voltage Margin Percent",
        "Mif Voltage Margin Percent",
        "Mfc Voltage Margin Percent",
        "Npu Voltage Margin Percent",
        "Audio Voltage Margin Percent",
        "Camera Voltage Margin Percent",
        "CP Voltage Margin Percent",
        "Display Voltage Margin Percent",
        "FSYS0 Voltage Margin Percent",
        "INT Voltage Margin Percent",
        "Internal Camera Voltage Margin Percent",
        "IVA Voltage Margin Percent",
        "Score Voltage Margin Percent"
    };

    private static final int VOLTAGE_MAX_PROGRESS = 30;
    private static final int VOLTAGE_OFFSET = 15;
    private static final int WRITE_VERIFY_DELAY_MS = 100;

    private String mPendingGovLittle = null;
    private int mPendingMaxFreqLittle = -1;
    private int mPendingMinFreqLittle = -1;

    private String mPendingGovBig = null;
    private int mPendingMaxFreqBig = -1;
    private int mPendingMinFreqBig = -1;

    private String mPendingGovPrime = null;
    private int mPendingMaxFreqPrime = -1;
    private int mPendingMinFreqPrime = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCpuBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mSysfs = SysfsReader.getInstance();
        mRootUtils = RootUtils.getInstance();
        mLogManager = LogManager.getInstance();

        setupCoreBindings();
        loadInitialData();
        setupListeners();

        setupScreenStateReceiver();
    }

    private void setupScreenStateReceiver() {
        mScreenStateReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || intent.getAction() == null) return;

                String action = intent.getAction();
                boolean protectionActive = mIsReceiverRegistered;

                if (!protectionActive) return;

                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    mExecutor.submit(() -> {
                        if (mUserSelectedMinFreqLittle > 0) mRootUtils.writeToFile(POLICY0_PATH + "/scaling_min_freq", String.valueOf(mSafeMinFreqLittle));
                        if (mUserSelectedGovLittle != null) mRootUtils.writeToFile(POLICY0_PATH + "/scaling_governor", mSafeGov);

                        if (mUserSelectedMinFreqBig > 0) mRootUtils.writeToFile(POLICY4_PATH + "/scaling_min_freq", String.valueOf(mSafeMinFreqBig));
                        if (mUserSelectedGovBig != null) mRootUtils.writeToFile(POLICY4_PATH + "/scaling_governor", mSafeGov);

                        if (mUserSelectedMinFreqPrime > 0) mRootUtils.writeToFile(POLICY6_PATH + "/scaling_min_freq", String.valueOf(mSafeMinFreqPrime));
                        if (mUserSelectedGovPrime != null) mRootUtils.writeToFile(POLICY6_PATH + "/scaling_governor", mSafeGov);
                    });
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    mExecutor.submit(() -> {
                        if (mUserSelectedMinFreqLittle > 0) mRootUtils.writeToFile(POLICY0_PATH + "/scaling_min_freq", String.valueOf(mUserSelectedMinFreqLittle));
                        if (mUserSelectedGovLittle != null) mRootUtils.writeToFile(POLICY0_PATH + "/scaling_governor", mUserSelectedGovLittle);

                        if (mUserSelectedMinFreqBig > 0) mRootUtils.writeToFile(POLICY4_PATH + "/scaling_min_freq", String.valueOf(mUserSelectedMinFreqBig));
                        if (mUserSelectedGovBig != null) mRootUtils.writeToFile(POLICY4_PATH + "/scaling_governor", mUserSelectedGovBig);

                        if (mUserSelectedMinFreqPrime > 0) mRootUtils.writeToFile(POLICY6_PATH + "/scaling_min_freq", String.valueOf(mUserSelectedMinFreqPrime));
                        if (mUserSelectedGovPrime != null) mRootUtils.writeToFile(POLICY6_PATH + "/scaling_governor", mUserSelectedGovPrime);
                    });
                }
            }
        };
    }

    private void registerProtection() {
        if (!mIsReceiverRegistered && getActivity() != null) {
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            getActivity().registerReceiver(mScreenStateReceiver, filter);
            mIsReceiverRegistered = true;
        }
    }

    private void unregisterProtection() {
        if (mIsReceiverRegistered && getActivity() != null) {
            try {
                getActivity().unregisterReceiver(mScreenStateReceiver);
            } catch (IllegalArgumentException e) {
            }
            mIsReceiverRegistered = false;
        }
    }

    private void checkProtectionStatus() {
        boolean needed = (mUserSelectedMinFreqLittle > 0) || (mUserSelectedGovLittle != null) ||
                         (mUserSelectedMinFreqBig > 0) || (mUserSelectedGovBig != null) ||
                         (mUserSelectedMinFreqPrime > 0) || (mUserSelectedGovPrime != null);
        if (needed) {
            registerProtection();
        } else {
            unregisterProtection();
        }
    }

    private void setupCoreBindings() {
        mCoreBindings[0] = binding.core0;
        mCoreBindings[1] = binding.core1;
        mCoreBindings[2] = binding.core2;
        mCoreBindings[3] = binding.core3;
        mCoreBindings[4] = binding.core4;
        mCoreBindings[5] = binding.core5;
        mCoreBindings[6] = binding.core6;
        mCoreBindings[7] = binding.core7;
    }

    private void loadInitialData() {
        mExecutor.submit(() -> {
            String arch = mSysfs.readSysfs("/proc/cpuinfo").lines()
                    .filter(line -> line.contains("Architecture"))
                    .findFirst().map(s -> s.split(":")[1].trim()).orElse("arm64-v8a");
            String model = mSysfs.readSysfs("/proc/cpuinfo").lines()
                    .filter(line -> line.contains("Hardware"))
                    .findFirst().map(s -> s.split(":")[1].trim()).orElse("Exynos 9820");

            boolean policy0Exists = mSysfs.sysfsExists(POLICY0_PATH);
            String[] govsLittle = policy0Exists ? mSysfs.readSysfsArray(POLICY0_PATH + "/scaling_available_governors", " ") : new String[0];

            if (govsLittle.length > 0) {
                List<String> govList = Arrays.asList(govsLittle);
                if (govList.contains("powersave")) mSafeGov = "powersave";
                else if (govList.contains("schedutil")) mSafeGov = "schedutil";
                else if (govList.contains("interactive")) mSafeGov = "interactive";
                else mSafeGov = govList.get(0);
            }

            String curGovLittle = policy0Exists ? mSysfs.readSysfs(POLICY0_PATH + "/scaling_governor") : "";
            loadFrequencies(POLICY0_PATH, mFreqsLittle);
            if (!mFreqsLittle.isEmpty()) mSafeMinFreqLittle = mFreqsLittle.get(0);

            int maxFreqLittle = policy0Exists ? mSysfs.readSysfsInt(POLICY0_PATH + "/scaling_max_freq", 0) : 0;
            int minFreqLittle = policy0Exists ? mSysfs.readSysfsInt(POLICY0_PATH + "/scaling_min_freq", 0) : 0;

            boolean policy4Exists = mSysfs.sysfsExists(POLICY4_PATH);
            String[] govsBig = policy4Exists ? mSysfs.readSysfsArray(POLICY4_PATH + "/scaling_available_governors", " ") : new String[0];
            String curGovBig = policy4Exists ? mSysfs.readSysfs(POLICY4_PATH + "/scaling_governor") : "";
            loadFrequencies(POLICY4_PATH, mFreqsBig);
            if (!mFreqsBig.isEmpty()) mSafeMinFreqBig = mFreqsBig.get(0);

            int maxFreqBig = policy4Exists ? mSysfs.readSysfsInt(POLICY4_PATH + "/scaling_max_freq", 0) : 0;
            int minFreqBig = policy4Exists ? mSysfs.readSysfsInt(POLICY4_PATH + "/scaling_min_freq", 0) : 0;

            boolean policy6Exists = mSysfs.sysfsExists(POLICY6_PATH);
            String[] govsPrime = policy6Exists ? mSysfs.readSysfsArray(POLICY6_PATH + "/scaling_available_governors", " ") : new String[0];
            String curGovPrime = policy6Exists ? mSysfs.readSysfs(POLICY6_PATH + "/scaling_governor") : "";
            loadFrequencies(POLICY6_PATH, mFreqsPrime);
            if (!mFreqsPrime.isEmpty()) mSafeMinFreqPrime = mFreqsPrime.get(0);

            int maxFreqPrime = policy6Exists ? mSysfs.readSysfsInt(POLICY6_PATH + "/scaling_max_freq", 0) : 0;
            int minFreqPrime = policy6Exists ? mSysfs.readSysfsInt(POLICY6_PATH + "/scaling_min_freq", 0) : 0;

            boolean[] coreOnline = new boolean[8];
            boolean[] coreOnlinePathExists = new boolean[8];
            for (int i = 0; i < 8; i++) {
                String path = String.format(Locale.US, CPU_ONLINE_PATH_FORMAT, i);
                coreOnlinePathExists[i] = mSysfs.sysfsExists(path);
                coreOnline[i] = coreOnlinePathExists[i] && mSysfs.readSysfsInt(path, 0) == 1;
            }

            mAvailableVoltageControls.clear();
            boolean voltagePathsExist = false;
            for (int i = 0; i < VOLTAGE_PATHS.length; i++) {
                if (mSysfs.sysfsExists(VOLTAGE_PATHS[i])) {
                    mAvailableVoltageControls.put(VOLTAGE_LABELS[i], VOLTAGE_PATHS[i]);
                    voltagePathsExist = true;
                }
            }
            final boolean finalVoltagePathsExist = voltagePathsExist;

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;
                binding.textCpuModel.setText(getString(R.string.cpu_model_format, model));
                binding.textCpuArch.setText(getString(R.string.cpu_arch_format, arch));

                if (binding.cardLittleCluster != null) binding.cardLittleCluster.setVisibility(policy0Exists ? View.VISIBLE : View.GONE);
                if (policy0Exists) {
                    setupGovernorSpinner(binding.spinnerGovLittle, govsLittle, curGovLittle);
                    setupFreqDropdown(binding.spinnerMaxFreqLittle, mFreqsLittle, maxFreqLittle, false);
                    setupFreqDropdown(binding.spinnerMinFreqLittle, mFreqsLittle, minFreqLittle, true);
                }

                if (binding.cardBigCluster != null) binding.cardBigCluster.setVisibility(policy4Exists ? View.VISIBLE : View.GONE);
                if (policy4Exists) {
                    setupGovernorSpinner(binding.spinnerGovBig, govsBig, curGovBig);
                    setupFreqDropdown(binding.spinnerMaxFreqBig, mFreqsBig, maxFreqBig, false);
                    setupFreqDropdown(binding.spinnerMinFreqBig, mFreqsBig, minFreqBig, true);
                }

                if (binding.cardPrimeCluster != null) binding.cardPrimeCluster.setVisibility(policy6Exists ? View.VISIBLE : View.GONE);
                if (policy6Exists) {
                    setupGovernorSpinner(binding.spinnerGovPrime, govsPrime, curGovPrime);
                    setupFreqDropdown(binding.spinnerMaxFreqPrime, mFreqsPrime, maxFreqPrime, false);
                    setupFreqDropdown(binding.spinnerMinFreqPrime, mFreqsPrime, minFreqPrime, true);
                }

                if (binding.cardCoreControl != null) binding.cardCoreControl.setVisibility(coreOnlinePathExists[1] ? View.VISIBLE : View.GONE);
                for (int i = 0; i < 8; i++) {
                    if (mCoreBindings[i] == null) continue;
                    mCoreBindings[i].switchCoreOnline.setText(getString(R.string.cpu_core_label, i));
                    mCoreBindings[i].switchCoreOnline.setContentDescription(getString(R.string.cd_core_online_switch, i));
                    if (coreOnlinePathExists[i]) {
                        mCoreBindings[i].switchCoreOnline.setChecked(coreOnline[i]);
                        mCoreBindings[i].switchCoreOnline.setEnabled(i != 0);
                        mCoreBindings[i].getRoot().setVisibility(View.VISIBLE);
                    } else {
                        mCoreBindings[i].getRoot().setVisibility(View.GONE);
                    }
                }

                if (binding.cardVoltageMargin != null) {
                    binding.cardVoltageMargin.setVisibility(finalVoltagePathsExist ? View.VISIBLE : View.GONE);
                }
                if (finalVoltagePathsExist && getContext() != null) {
                    List<String> availableLabels = new ArrayList<>(mAvailableVoltageControls.keySet());

                    final Map<String, Integer> priorityMap = new HashMap<>();
                    priorityMap.put("Big Voltage Margin Percent", 1);
                    priorityMap.put("Middle Voltage Margin Percent", 2);
                    priorityMap.put("Little Voltage Margin Percent", 3);
                    priorityMap.put("Gpu Voltage Margin Percent", 4);

                    Collections.sort(availableLabels, (s1, s2) -> {
                        int priority1 = priorityMap.getOrDefault(s1, Integer.MAX_VALUE);
                        int priority2 = priorityMap.getOrDefault(s2, Integer.MAX_VALUE);

                        if (priority1 != Integer.MAX_VALUE || priority2 != Integer.MAX_VALUE) {
                            return Integer.compare(priority1, priority2);
                        } else {
                            return s1.compareTo(s2);
                        }
                    });

                    ArrayAdapter<String> voltageAdapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_dropdown_item, availableLabels);
                    binding.spinnerVoltageParameter.setAdapter(voltageAdapter);

                    binding.layoutVoltageSliderContainer.setVisibility(View.GONE);
                    binding.buttonApplyVoltage.setVisibility(View.GONE);
                }
            });
        });
    }

    private void loadFrequencies(String policyPath, List<Integer> freqList) {
        freqList.clear();
        String path = policyPath + "/scaling_available_frequencies";
        if (!mSysfs.sysfsExists(path)) return;

        String[] freqs = mSysfs.readSysfsArray(path, " ");
        for (String freq : freqs) {
            try {
                freqList.add(Integer.parseInt(freq.trim()));
            } catch (NumberFormatException e) {
            }
        }
        Collections.sort(freqList);
    }

    private void setupGovernorSpinner(AutoCompleteTextView spinner, String[] governors, String current) {
        if (governors == null || governors.length == 0 || getContext() == null) {
            spinner.setEnabled(false);
            spinner.setText(getString(R.string.na), false);
            return;
        }
        spinner.setEnabled(true);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_dropdown_item, governors);
        spinner.setAdapter(adapter);
        spinner.setText(current, false);
    }

    private void setupFreqDropdown(AutoCompleteTextView spinner, List<Integer> freqs, int currentFreq, boolean reverseOrder) {
        if (freqs.isEmpty() || getContext() == null) {
            spinner.setEnabled(false);
            spinner.setText(getString(R.string.na), false);
            return;
        }
        spinner.setEnabled(true);

        List<Integer> sortedFreqs = new ArrayList<>(freqs);
        if (reverseOrder) {
            Collections.reverse(sortedFreqs);
        }

        List<String> freqStrings = new ArrayList<>();
        for (int freq : sortedFreqs) {
            freqStrings.add((freq / 1000) + " MHz");
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_dropdown_item, freqStrings);
        spinner.setAdapter(adapter);

        String currentFreqString = (currentFreq / 1000) + " MHz";
        if (!freqStrings.contains(currentFreqString)) {
            currentFreqString = findClosestFreqString(sortedFreqs, currentFreq);
        }
        spinner.setText(currentFreqString, false);
    }

    private String findClosestFreqString(List<Integer> sortedFreqs, int currentFreq) {
        int closestVal = Integer.MAX_VALUE;
        int closestFreq = sortedFreqs.get(0);
        for (int freq : sortedFreqs) {
            int diff = Math.abs(freq - currentFreq);
            if (diff < closestVal) {
                closestVal = diff;
                closestFreq = freq;
            }
        }
        return (closestFreq / 1000) + " MHz";
    }

    private void setupListeners() {
        if (mSysfs.sysfsExists(POLICY0_PATH)) {
            binding.spinnerGovLittle.setOnItemClickListener((parent, view, position, id) -> {
                mPendingGovLittle = (String) parent.getItemAtPosition(position);
                binding.buttonApplyLittle.setEnabled(true);
            });
            binding.spinnerMaxFreqLittle.setOnItemClickListener((parent, view, position, id) -> {
                String freqString = (String) parent.getItemAtPosition(position);
                mPendingMaxFreqLittle = Integer.parseInt(freqString.split(" ")[0]) * 1000;
                binding.buttonApplyLittle.setEnabled(true);
            });
            binding.spinnerMinFreqLittle.setOnItemClickListener((parent, view, position, id) -> {
                String freqString = (String) parent.getItemAtPosition(position);
                mPendingMinFreqLittle = Integer.parseInt(freqString.split(" ")[0]) * 1000;
                binding.buttonApplyLittle.setEnabled(true);
            });
        }

        if (mSysfs.sysfsExists(POLICY4_PATH)) {
            binding.spinnerGovBig.setOnItemClickListener((parent, view, position, id) -> {
                mPendingGovBig = (String) parent.getItemAtPosition(position);
                binding.buttonApplyBig.setEnabled(true);
            });
            binding.spinnerMaxFreqBig.setOnItemClickListener((parent, view, position, id) -> {
                String freqString = (String) parent.getItemAtPosition(position);
                mPendingMaxFreqBig = Integer.parseInt(freqString.split(" ")[0]) * 1000;
                binding.buttonApplyBig.setEnabled(true);
            });
            binding.spinnerMinFreqBig.setOnItemClickListener((parent, view, position, id) -> {
                String freqString = (String) parent.getItemAtPosition(position);
                mPendingMinFreqBig = Integer.parseInt(freqString.split(" ")[0]) * 1000;
                binding.buttonApplyBig.setEnabled(true);
            });
        }

        if (mSysfs.sysfsExists(POLICY6_PATH)) {
            binding.spinnerGovPrime.setOnItemClickListener((parent, view, position, id) -> {
                mPendingGovPrime = (String) parent.getItemAtPosition(position);
                binding.buttonApplyPrime.setEnabled(true);
            });
            binding.spinnerMaxFreqPrime.setOnItemClickListener((parent, view, position, id) -> {
                String freqString = (String) parent.getItemAtPosition(position);
                mPendingMaxFreqPrime = Integer.parseInt(freqString.split(" ")[0]) * 1000;
                binding.buttonApplyPrime.setEnabled(true);
            });
            binding.spinnerMinFreqPrime.setOnItemClickListener((parent, view, position, id) -> {
                String freqString = (String) parent.getItemAtPosition(position);
                mPendingMinFreqPrime = Integer.parseInt(freqString.split(" ")[0]) * 1000;
                binding.buttonApplyPrime.setEnabled(true);
            });
        }

        if (binding.buttonApplyLittle != null && mSysfs.sysfsExists(POLICY0_PATH)) {
            binding.buttonApplyLittle.setOnClickListener(v -> applyClusterSettings(
                    POLICY0_PATH, "Little",
                    mPendingGovLittle, mPendingMaxFreqLittle, mPendingMinFreqLittle,
                    binding.buttonApplyLittle
            ));
        }
        if (binding.buttonApplyBig != null && mSysfs.sysfsExists(POLICY4_PATH)) {
            binding.buttonApplyBig.setOnClickListener(v -> applyClusterSettings(
                    POLICY4_PATH, "Big",
                    mPendingGovBig, mPendingMaxFreqBig, mPendingMinFreqBig,
                    binding.buttonApplyBig
            ));
        }
        if (binding.buttonApplyPrime != null && mSysfs.sysfsExists(POLICY6_PATH)) {
            binding.buttonApplyPrime.setOnClickListener(v -> applyClusterSettings(
                    POLICY6_PATH, "Prime",
                    mPendingGovPrime, mPendingMaxFreqPrime, mPendingMinFreqPrime,
                    binding.buttonApplyPrime
            ));
        }

        for (int i = 1; i < 8; i++) {
            final int coreId = i;
            String path = String.format(Locale.US, CPU_ONLINE_PATH_FORMAT, i);
            if (mSysfs.sysfsExists(path)) {
                mCoreBindings[i].switchCoreOnline.setOnCheckedChangeListener((button, isChecked) -> {
                    if (!button.isPressed()) return;
                    handleCoreToggle(coreId, isChecked);
                    button.setChecked(!isChecked);
                });
            }
        }

        if (binding.cardVoltageMargin.getVisibility() == View.VISIBLE) {
            setupNewVoltageListeners();
        }
    }

    private void setupNewVoltageListeners() {
        if (binding == null) return;

        binding.spinnerVoltageParameter.setOnItemClickListener((parent, view, position, id) -> {
            String selectedLabel = (String) parent.getItemAtPosition(position);
            String path = mAvailableVoltageControls.get(selectedLabel);
            if (path == null) return;

            binding.layoutVoltageSliderContainer.setVisibility(View.VISIBLE);
            binding.buttonApplyVoltage.setVisibility(View.VISIBLE);

            TextView label = binding.voltageSliderDynamic.voltageSliderLabel;
            label.setText(selectedLabel);

            mExecutor.submit(() -> {
                int valueFromFile = mSysfs.readSysfsInt(path, 0);

                final int currentValue = mPendingVoltageChanges.containsKey(path)
                        ? mPendingVoltageChanges.get(path)
                        : valueFromFile;

                int progress = currentValue + VOLTAGE_OFFSET;
                if (progress < 0) progress = 0;
                if (progress > VOLTAGE_MAX_PROGRESS) progress = VOLTAGE_MAX_PROGRESS;

                final int finalProgress = progress;

                mHandler.post(() -> {
                    if (binding == null) return;

                    TextView valueText = binding.voltageSliderDynamic.voltageSliderValue;
                    SeekBar seekbar = binding.voltageSliderDynamic.voltageSliderSeekbar;

                    valueText.setText(String.valueOf(currentValue));
                    seekbar.setMax(VOLTAGE_MAX_PROGRESS);
                    seekbar.setProgress(finalProgress);
                });
            });
        });

        SeekBar dynamicSeekbar = binding.voltageSliderDynamic.voltageSliderSeekbar;
        TextView dynamicValueText = binding.voltageSliderDynamic.voltageSliderValue;

        dynamicSeekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    int value = progress - VOLTAGE_OFFSET;
                    dynamicValueText.setText(String.valueOf(value));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                String selectedLabel = binding.spinnerVoltageParameter.getText().toString();
                String path = mAvailableVoltageControls.get(selectedLabel);
                if (path == null) return;

                int value = seekBar.getProgress() - VOLTAGE_OFFSET;

                mPendingVoltageChanges.put(path, value);

                binding.buttonApplyVoltage.setEnabled(true);
            }
        });

        binding.buttonApplyVoltage.setOnClickListener(v -> {
            applyVoltageChanges();
            v.setEnabled(false);
        });
    }

    private void applyVoltageChanges() {
        if (mPendingVoltageChanges.isEmpty()) {
            showToast("No voltage changes to apply.");
            return;
        }

        Map<String, Integer> changesToApply = new HashMap<>(mPendingVoltageChanges);
        mPendingVoltageChanges.clear();

        mExecutor.submit(() -> {
            boolean allSuccess = true;
            for (Map.Entry<String, Integer> entry : changesToApply.entrySet()) {
                String path = entry.getKey();
                String value = String.valueOf(entry.getValue());
                String label = "";
                for (Map.Entry<String, String> controlEntry : mAvailableVoltageControls.entrySet()) {
                    if (controlEntry.getValue().equals(path)) {
                        label = controlEntry.getKey();
                        break;
                    }
                }

                String successMsg = String.format(Locale.US, "%s set to %s", label, value);
                String failMsg = String.format(Locale.US, "Failed to set %s", label);

                applySettingAndVerify(path, value, successMsg, failMsg);
            }
        });
    }

    private void applyClusterSettings(String policyPath, String clusterName,
                                      String pendingGov, int pendingMax, int pendingMin,
                                      com.google.android.material.button.MaterialButton button) {

        boolean appliedSomething = false;

        if (pendingGov != null) {
            if (policyPath.equals(POLICY0_PATH)) {
                mUserSelectedGovLittle = !pendingGov.equals(mSafeGov) ? pendingGov : null;
            } else if (policyPath.equals(POLICY4_PATH)) {
                mUserSelectedGovBig = !pendingGov.equals(mSafeGov) ? pendingGov : null;
            } else if (policyPath.equals(POLICY6_PATH)) {
                mUserSelectedGovPrime = !pendingGov.equals(mSafeGov) ? pendingGov : null;
            }
            checkProtectionStatus();

            applySettingAndVerify(policyPath + "/scaling_governor", pendingGov,
                    getString(R.string.toast_governor_set, pendingGov),
                    getString(R.string.error_failed_apply));
            appliedSomething = true;
        }

        if (pendingMin != -1) {
            if (policyPath.equals(POLICY0_PATH)) {
                mUserSelectedMinFreqLittle = pendingMin > 520000 ? pendingMin : -1;
            } else if (policyPath.equals(POLICY4_PATH)) {
                mUserSelectedMinFreqBig = pendingMin > 600000 ? pendingMin : -1;
            } else if (policyPath.equals(POLICY6_PATH)) {
                mUserSelectedMinFreqPrime = pendingMin > 800000 ? pendingMin : -1;
            }
            checkProtectionStatus();

            applySettingAndVerify(policyPath + "/scaling_min_freq", String.valueOf(pendingMin),
                    getString(R.string.toast_frequency_set, pendingMin / 1000),
                    getString(R.string.error_failed_apply));
            appliedSomething = true;
        }
        if (pendingMax != -1) {
            applySettingAndVerify(policyPath + "/scaling_max_freq", String.valueOf(pendingMax),
                    getString(R.string.toast_frequency_set, pendingMax / 1000),
                    getString(R.string.error_failed_apply));
            appliedSomething = true;
        }

        if (policyPath.equals(POLICY0_PATH)) {
            mPendingGovLittle = null;
            mPendingMaxFreqLittle = -1;
            mPendingMinFreqLittle = -1;
        } else if (policyPath.equals(POLICY4_PATH)) {
            mPendingGovBig = null;
            mPendingMaxFreqBig = -1;
            mPendingMinFreqBig = -1;
        } else if (policyPath.equals(POLICY6_PATH)) {
            mPendingGovPrime = null;
            mPendingMaxFreqPrime = -1;
            mPendingMinFreqPrime = -1;
        }

        if (appliedSomething && button != null) {
            button.setEnabled(false);
            showToast(clusterName + " cluster settings applied");
        }
    }

    private void handleCoreToggle(int coreId, boolean isChecked) {
        String action = isChecked ? "online" : "offline";
        String path = String.format(Locale.US, CPU_ONLINE_PATH_FORMAT, coreId);

        if (!mSysfs.sysfsExists(path)) {
            showToast(getString(R.string.error_path_not_exist));
            return;
        }

        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_confirm_core_change)
                .setMessage(getString(R.string.toast_confirm_core_change_message, coreId, action))
                .setPositiveButton(R.string.dialog_continue, (dialog, which) -> {
                    mExecutor.submit(() -> {
                        String value = isChecked ? "1" : "0";
                        boolean writeSuccess = mRootUtils.writeToFile(path, value);

                        final boolean[] verifiedWrapper = {false};
                        if (writeSuccess) {
                            try {
                                Thread.sleep(WRITE_VERIFY_DELAY_MS);
                                mSysfs.clearCache(path);
                                String readBack = mSysfs.readSysfs(path);
                                verifiedWrapper[0] = readBack.equals(value);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            } catch (Exception e) {
                            }
                        }

                        final boolean verified = verifiedWrapper[0];

                        mHandler.post(() -> {
                            if (!isAdded() || binding == null) return;
                            if (writeSuccess && verified) {
                                mCoreBindings[coreId].switchCoreOnline.setChecked(isChecked);
                                showToast(getString(R.string.toast_core_now_status, coreId, action));
                            } else {
                                mCoreBindings[coreId].switchCoreOnline.setChecked(!isChecked);
                                showToast(getString(R.string.toast_failed_core_status, coreId, action));
                            }
                        });
                    });
                })
                .setNegativeButton(R.string.dialog_cancel, (dialog, which) -> {
                })
                .show();
    }

    private void applySettingAndVerify(String path, String value, String successMessage, String failureMessage) {
        if (value == null) {
            showToast("Cannot apply null value to " + path);
            return;
        }
        if (!mSysfs.sysfsExists(path)) {
            showToast(getString(R.string.error_path_not_exist));
            return;
        }

        mExecutor.submit(() -> {
            boolean writeSuccess = mRootUtils.writeToFile(path, value);

            if (!writeSuccess) {
                showToast(failureMessage);
                return;
            }

            boolean verified = false;
            String readValue = "";
            try {
                Thread.sleep(WRITE_VERIFY_DELAY_MS);
                mSysfs.clearCache(path);
                readValue = mSysfs.readSysfs(path).trim();
                verified = readValue.contains(value.trim());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                mSysfs.clearCache(path);
                readValue = mSysfs.readSysfs(path).trim();
                verified = readValue.contains(value.trim());
            } catch (Exception e) {
            }

            if (verified) {
                showToast(successMessage);
            } else {
                showToast(failureMessage + " (Verification failed)");
            }
        });
    }

    private final Runnable mUpdateCoreFreqsRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || binding == null) return;
            mExecutor.submit(() -> {
                int[] freqs = new int[8];
                for (int i = 0; i < 8; i++) {
                    String path = String.format(Locale.US, CPU_CUR_FREQ_PATH_FORMAT, i);
                    String policyPath = "";
                    if (i < 4) policyPath = POLICY0_PATH;
                    else if (i < 6) policyPath = POLICY4_PATH;
                    else policyPath = POLICY6_PATH;

                    if (mSysfs.sysfsExists(policyPath) && mSysfs.sysfsExists(path)) {
                        freqs[i] = mSysfs.readSysfsInt(path, 0);
                    } else {
                        freqs[i] = 0;
                    }
                }

                mHandler.post(() -> {
                    if (!isAdded() || binding == null) return;
                    for (int i = 0; i < 8; i++) {
                        if (mCoreBindings[i] != null && mCoreBindings[i].getRoot().getVisibility() == View.VISIBLE) {
                            if (freqs[i] > 0) {
                                mCoreBindings[i].textCoreFreq.setText(getString(R.string.core_freq_label, freqs[i] / 1000));
                            } else {
                                mCoreBindings[i].textCoreFreq.setText(R.string.offline);
                            }
                        }
                    }
                });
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
        mHandler.post(mUpdateCoreFreqsRunnable);
    }

    @Override
    public void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mUpdateCoreFreqsRunnable);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandler.removeCallbacks(mUpdateCoreFreqsRunnable);

        unregisterProtection();

        mHandler.removeCallbacksAndMessages(null);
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
