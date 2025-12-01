package com.freerunner.kernelmanager.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentProfileEditorBinding;
import com.freerunner.kernelmanager.databinding.IncludeProfileSliderBinding;
import com.freerunner.kernelmanager.models.SystemProfile;
import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.IoSchedulerSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;
import com.freerunner.kernelmanager.models.profile.PolicySettings;
import com.freerunner.kernelmanager.models.profile.VoltageSettings;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.freerunner.kernelmanager.utils.SysfsReader;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProfileEditorFragment extends Fragment {

    private static final String ARG_PROFILE_NAME = "profileName";
    private FragmentProfileEditorBinding binding;

    private PreferencesManager mPrefsManager;
    private SysfsReader mSysfs;
    private LogManager mLogManager;
    private ExecutorService mExecutor;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private SystemProfile mProfile;
    private String mProfileName;

    private final List<Integer> mFreqsLittle = new ArrayList<>();
    private final List<Integer> mFreqsBig = new ArrayList<>();
    private final List<Integer> mFreqsPrime = new ArrayList<>();
    private String[] mGovsLittle = new String[0];
    private String[] mGovsBig = new String[0];
    private String[] mGovsPrime = new String[0];
    private String[] mGpuGovs = new String[0];
    private String[] mTcpAlgos = new String[0];
    private String[] mIoSchedulers = new String[0];

    private String mGpuPathPrefix = null;

    private static final int VOLTAGE_MAX_PROGRESS = 30;
    private static final int VOLTAGE_OFFSET = 15;

    private final Map<String, Integer> mProfileVoltageValues = new HashMap<>();

    private static final String[] VOLTAGE_LABELS = {
        "Little Voltage Margin Percent", "Middle Voltage Margin Percent", "Big Voltage Margin Percent",
        "Gpu Voltage Margin Percent", "Mif Voltage Margin Percent", "Mfc Voltage Margin Percent",
        "Npu Voltage Margin Percent", "Audio Voltage Margin Percent", "Camera Voltage Margin Percent",
        "CP Voltage Margin Percent", "Display Voltage Margin Percent", "FSYS0 Voltage Margin Percent",
        "INT Voltage Margin Percent", "Internal Camera Voltage Margin Percent", "IVA Voltage Margin Percent",
        "Score Voltage Margin Percent"
    };

    public static ProfileEditorFragment newInstance(@Nullable String profileName) {
        ProfileEditorFragment fragment = new ProfileEditorFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PROFILE_NAME, profileName);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mPrefsManager = PreferencesManager.getInstance(requireContext());
        mSysfs = SysfsReader.getInstance();
        mLogManager = LogManager.getInstance();
        mExecutor = Executors.newSingleThreadExecutor();

        if (getArguments() != null) {
            mProfileName = getArguments().getString(ARG_PROFILE_NAME);
        }

        setupToolbar();
        loadSystemData();
    }

    private void setupToolbar() {
        if (mProfileName == null) {
            binding.toolbarProfileEditor.setTitle(R.string.add_profile);
        } else {
            binding.toolbarProfileEditor.setTitle(mProfileName);
        }
        binding.toolbarProfileEditor.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
        binding.toolbarProfileEditor.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_save_profile) {
                saveProfileAndExit();
                return true;
            }
            return false;
        });
    }

    private void loadSystemData() {
        mExecutor.submit(() -> {
            loadFrequencies(CpuFragment.POLICY0_PATH + "/scaling_available_frequencies", mFreqsLittle);
            loadFrequencies(CpuFragment.POLICY4_PATH + "/scaling_available_frequencies", mFreqsBig);
            loadFrequencies(CpuFragment.POLICY6_PATH + "/scaling_available_frequencies", mFreqsPrime);

            mGovsLittle = mSysfs.readSysfsArray(CpuFragment.POLICY0_PATH + "/scaling_available_governors", " ");
            mGovsBig = mSysfs.readSysfsArray(CpuFragment.POLICY4_PATH + "/scaling_available_governors", " ");
            mGovsPrime = mSysfs.readSysfsArray(CpuFragment.POLICY6_PATH + "/scaling_available_governors", " ");

            mGpuPathPrefix = determineGpuPathPrefix();
            if (mGpuPathPrefix != null) {
                String govPath = mGpuPathPrefix + (mGpuPathPrefix.contains("devfreq") ? "available_governors" : "gpu_available_governor");
                mGpuGovs = mSysfs.readSysfsArray(govPath, " ");
            }

            mTcpAlgos = mSysfs.readSysfsArray("/proc/sys/net/ipv4/tcp_available_congestion_control", " ");

            String blockDevice = findBlockDevice();
            if (blockDevice != null) {
                String schedPath = blockDevice + "/queue/scheduler";
                mIoSchedulers = mSysfs.readSysfs(schedPath).trim().replaceAll("\\[|\\]", "").split(" ");
            }

            Map<String, SystemProfile> profiles = mPrefsManager.loadCustomProfiles();
            if (mProfileName != null && profiles.containsKey(mProfileName)) {
                mProfile = profiles.get(mProfileName);
            } else {
                mProfile = new SystemProfile.Builder().setName(mProfileName).build();
            }

            initializeVoltageMap();

            mHandler.post(this::populateUi);
        });
    }

    private void initializeVoltageMap() {
        VoltageSettings v = (mProfile.getCpuSettings() != null) ? mProfile.getCpuSettings().getVoltage_settings() : null;
        int[] values = {
                v != null ? v.getLit_margin_percent() : 0, v != null ? v.getMid_margin_percent() : 0,
                v != null ? v.getBig_margin_percent() : 0, v != null ? v.getG3d_margin_percent() : 0,
                v != null ? v.getMif_margin_percent() : 0, v != null ? v.getMfc_margin_percent() : 0,
                v != null ? v.getNpu_margin_percent() : 0, v != null ? v.getAud_margin_percent() : 0,
                v != null ? v.getCam_margin_percent() : 0, v != null ? v.getCp_margin_percent() : 0,
                v != null ? v.getDisp_margin_percent() : 0, v != null ? v.getFsys0_margin_percent() : 0,
                v != null ? v.getInt_margin_percent() : 0, v != null ? v.getIntcam_margin_percent() : 0,
                v != null ? v.getIva_margin_percent() : 0, v != null ? v.getScore_margin_percent() : 0
        };

        mProfileVoltageValues.clear();
        for (int i = 0; i < VOLTAGE_LABELS.length; i++) {
            mProfileVoltageValues.put(VOLTAGE_LABELS[i], values[i]);
        }
    }

    private void populateUi() {
        if (!isAdded()) return;

        populateCpuUi();
        populateGpuUi();
        populateMemoryUi();
        populateVoltageUi();
        setupNewVoltageListeners();
    }

    private void populateCpuUi() {
        PolicySettings p0 = mProfile.getCpuSettings() != null ? mProfile.getCpuSettings().getPolicy0() : null;
        setupClusterUi(binding.profileSpinnerGovLittle, mGovsLittle,
                binding.profileSpinnerMaxFreqLittle,
                binding.profileSpinnerMinFreqLittle,
                mFreqsLittle, p0);

        PolicySettings p4 = mProfile.getCpuSettings() != null ? mProfile.getCpuSettings().getPolicy4() : null;
        setupClusterUi(binding.profileSpinnerGovBig, mGovsBig,
                binding.profileSpinnerMaxFreqBig,
                binding.profileSpinnerMinFreqBig,
                mFreqsBig, p4);

        PolicySettings p6 = mProfile.getCpuSettings() != null ? mProfile.getCpuSettings().getPolicy6() : null;
        setupClusterUi(binding.profileSpinnerGovPrime, mGovsPrime,
                binding.profileSpinnerMaxFreqPrime,
                binding.profileSpinnerMinFreqPrime,
                mFreqsPrime, p6);
    }

    private void setupClusterUi(AutoCompleteTextView govSpinner, String[] govs,
                                AutoCompleteTextView maxSpinner, AutoCompleteTextView minSpinner,
                                List<Integer> freqs, @Nullable PolicySettings policy) {

        setupGovernorSpinner(govSpinner, govs, policy != null ? policy.getGovernor() : null);

        setupFreqDropdown(maxSpinner, freqs,
                policy != null ? policy.getMax_freq() : (freqs.isEmpty() ? 0 : freqs.get(freqs.size() - 1)),
                false);

        setupFreqDropdown(minSpinner, freqs,
                policy != null ? policy.getMin_freq() : (freqs.isEmpty() ? 0 : freqs.get(0)),
                true);
    }

    private void setupGovernorSpinner(AutoCompleteTextView spinner, String[] governors, @Nullable String current) {
        if (governors == null || governors.length == 0 || getContext() == null) {
            spinner.setEnabled(false);
            spinner.setText(getString(R.string.na), false);
            return;
        }
        spinner.setEnabled(true);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_dropdown_item, governors);
        spinner.setAdapter(adapter);
        if (current != null) {
            spinner.setText(current, false);
        } else if (governors.length > 0) {
            spinner.setText(governors[0], false);
        }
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

    private void populateVoltageUi() {
        if (getContext() == null) return;
        List<String> availableLabels = new ArrayList<>(Arrays.asList(VOLTAGE_LABELS));
        ArrayAdapter<String> voltageAdapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_dropdown_item, availableLabels);
        binding.spinnerVoltageParameter.setAdapter(voltageAdapter);
        binding.layoutVoltageSliderContainer.setVisibility(View.GONE);
    }

    private void setupNewVoltageListeners() {
        if (binding == null) return;

        binding.spinnerVoltageParameter.setOnItemClickListener((parent, view, position, id) -> {
            String selectedLabel = (String) parent.getItemAtPosition(position);

            binding.layoutVoltageSliderContainer.setVisibility(View.VISIBLE);

            TextView label = binding.voltageSliderDynamic.voltageSliderLabel;
            label.setText(selectedLabel);

            Integer currentValue = mProfileVoltageValues.get(selectedLabel);
            if (currentValue == null) currentValue = 0;

            int progress = currentValue + VOLTAGE_OFFSET;
            if (progress < 0) progress = 0;
            if (progress > VOLTAGE_MAX_PROGRESS) progress = VOLTAGE_MAX_PROGRESS;

            TextView valueText = binding.voltageSliderDynamic.voltageSliderValue;
            SeekBar seekbar = binding.voltageSliderDynamic.voltageSliderSeekbar;

            valueText.setText(String.valueOf(currentValue));
            seekbar.setMax(VOLTAGE_MAX_PROGRESS);
            seekbar.setProgress(progress);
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
                if (selectedLabel.isEmpty()) return;

                int value = seekBar.getProgress() - VOLTAGE_OFFSET;
                mProfileVoltageValues.put(selectedLabel, value);
            }
        });
    }

    private void populateGpuUi() {
        GpuSettings g = mProfile.getGpuSettings();
        setupGovernorSpinner(binding.profileSpinnerGpuGovernor, mGpuGovs, g != null ? g.getGovernor() : null);
    }

    private void populateMemoryUi() {
        MemorySettings m = mProfile.getMemorySettings();

        setupGovernorSpinner(binding.profileSpinnerTcpCongestion, mTcpAlgos, m != null ? m.getTcp_congestion_algo() : null);

        IoSchedulerSettings io = (m != null) ? m.getIo_scheduler() : null;
        setupGovernorSpinner(binding.profileSpinnerIoScheduler, mIoSchedulers, io != null ? io.getScheduler() : null);
        binding.profileEditIoReadAhead.setText(String.valueOf(io != null ? io.getRead_ahead_kb() : 128));

        setupSlider(binding.profileSliderSwappiness, "VM Swappiness", 160, m != null ? m.getSwappiness() : 160, 0, "");
        setupSlider(binding.profileSliderDirtyRatio, "Dirty Ratio", 100, m != null && m.getDirty_ratio() != null ? m.getDirty_ratio() : 20, 0, "");
        setupSlider(binding.profileSliderDirtyBgRatio, "Dirty Background Ratio", 100, m != null && m.getDirty_background_ratio() != null ? m.getDirty_background_ratio() : 5, 0, "");
        setupSlider(binding.profileSliderVfsCache, "VFS Cache Pressure", 200, m != null && m.getVfs_cache_pressure() != null ? m.getVfs_cache_pressure() : 20, 0, "");
    }

    private void setupSlider(IncludeProfileSliderBinding sliderBinding, String label, int max, int progress, int offset, String unit) {
        sliderBinding.textSliderLabel.setText(String.format(Locale.US, "%s: %d%s", label, progress, unit));
        sliderBinding.seekbarSlider.setMax(max);
        sliderBinding.seekbarSlider.setProgress(progress + offset);

        sliderBinding.seekbarSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int i, boolean b) {
                if (b) {
                    sliderBinding.textSliderLabel.setText(String.format(Locale.US, "%s: %d%s", label, i - offset, unit));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void saveProfileAndExit() {
        if (mProfileName == null) {
            promptForProfileNameAndSave();
        } else {
            executeSave(mProfileName);
        }
    }

    private void promptForProfileNameAndSave() {
        if (getContext() == null) return;
        final EditText input = createProfileNameEditText();

        new AlertDialog.Builder(getContext())
            .setTitle(R.string.save_custom_profile_title)
            .setView(createDialogLayout(input))
            .setPositiveButton(R.string.dialog_save, (dialog, which) -> {
                String profileName = input.getText().toString().trim();
                if (profileName.isEmpty()) {
                    showToast(getString(R.string.profile_name_empty_toast));
                    return;
                }

                Map<String, SystemProfile> profiles = mPrefsManager.loadCustomProfiles();
                if (profiles.containsKey(profileName)) {
                    showToast(getString(R.string.profile_name_exists));
                    return;
                }

                executeSave(profileName);
            })
            .setNegativeButton(R.string.dialog_cancel, null)
            .show();
    }

    private EditText createProfileNameEditText() {
        final EditText input = new EditText(getContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint(R.string.profile_name_hint);
        return input;
    }

    private FrameLayout createDialogLayout(EditText input) {
        FrameLayout container = new FrameLayout(getContext());
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        int margin = getResources().getDimensionPixelSize(R.dimen.padding_large);
        params.leftMargin = margin;
        params.rightMargin = margin;
        input.setLayoutParams(params);
        container.addView(input);
        return container;
    }

    private void executeSave(String profileName) {
        mExecutor.submit(() -> {
            CpuSettings cpuSettings = captureCpuSettings();
            GpuSettings gpuSettings = captureGpuSettings();
            MemorySettings memorySettings = captureMemorySettings();

            SystemProfile.Builder builder = new SystemProfile.Builder()
                    .setName(profileName)
                    .setType(SystemProfile.ProfileType.CUSTOM)
                    .setCpuSettings(cpuSettings)
                    .setGpuSettings(gpuSettings)
                    .setMemorySettings(memorySettings);

            SystemProfile savedProfile = builder.build();

            Map<String, SystemProfile> profiles = mPrefsManager.loadCustomProfiles();
            profiles.put(profileName, savedProfile);
            mPrefsManager.saveCustomProfiles(profiles);

            sendProfileReloadBroadcast();

            mHandler.post(() -> {
                if (!isAdded()) return;
                showToast(getString(R.string.profile_saved_toast, profileName));
                getParentFragmentManager().popBackStack();
            });
        });
    }

    private int getFreqFromSpinner(AutoCompleteTextView spinner, List<Integer> freqs, int defaultFreq) {
        if (freqs.isEmpty()) return defaultFreq;
        try {
            String freqString = spinner.getText().toString().split(" ")[0];
            return Integer.parseInt(freqString) * 1000;
        } catch (Exception e) {
            return defaultFreq;
        }
    }

    private CpuSettings captureCpuSettings() {
        PolicySettings p0 = new PolicySettings(
                binding.profileSpinnerGovLittle.getText().toString(),
                getFreqFromSpinner(binding.profileSpinnerMaxFreqLittle, mFreqsLittle, 0),
                getFreqFromSpinner(binding.profileSpinnerMinFreqLittle, mFreqsLittle, 0)
        );
        PolicySettings p4 = new PolicySettings(
                binding.profileSpinnerGovBig.getText().toString(),
                getFreqFromSpinner(binding.profileSpinnerMaxFreqBig, mFreqsBig, 0),
                getFreqFromSpinner(binding.profileSpinnerMinFreqBig, mFreqsBig, 0)
        );
        PolicySettings p6 = new PolicySettings(
                binding.profileSpinnerGovPrime.getText().toString(),
                getFreqFromSpinner(binding.profileSpinnerMaxFreqPrime, mFreqsPrime, 0),
                getFreqFromSpinner(binding.profileSpinnerMinFreqPrime, mFreqsPrime, 0)
        );

        VoltageSettings voltageSettings = new VoltageSettings(
                mProfileVoltageValues.get(VOLTAGE_LABELS[0]), mProfileVoltageValues.get(VOLTAGE_LABELS[1]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[2]), mProfileVoltageValues.get(VOLTAGE_LABELS[3]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[4]), mProfileVoltageValues.get(VOLTAGE_LABELS[5]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[6]), mProfileVoltageValues.get(VOLTAGE_LABELS[7]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[8]), mProfileVoltageValues.get(VOLTAGE_LABELS[9]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[10]), mProfileVoltageValues.get(VOLTAGE_LABELS[11]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[12]), mProfileVoltageValues.get(VOLTAGE_LABELS[13]),
                mProfileVoltageValues.get(VOLTAGE_LABELS[14]), mProfileVoltageValues.get(VOLTAGE_LABELS[15])
        );

        return new CpuSettings(p0, p4, p6, null, voltageSettings);
    }

    private GpuSettings captureGpuSettings() {
        return new GpuSettings(
            binding.profileSpinnerGpuGovernor.getText().toString(),
            0,
            0
        );
    }

    private MemorySettings captureMemorySettings() {
        IoSchedulerSettings io = new IoSchedulerSettings(
                binding.profileSpinnerIoScheduler.getText().toString(),
                getIntFromEditText(binding.profileEditIoReadAhead, 128)
        );
        return new MemorySettings(
                binding.profileSliderSwappiness.seekbarSlider.getProgress(),
                binding.profileSpinnerTcpCongestion.getText().toString(),
                io,
                binding.profileSliderDirtyRatio.seekbarSlider.getProgress(),
                binding.profileSliderDirtyBgRatio.seekbarSlider.getProgress(),
                binding.profileSliderVfsCache.seekbarSlider.getProgress()
        );
    }

    private int getIntFromEditText(TextInputEditText editText, int defaultValue) {
        try {
            return Integer.parseInt(editText.getText().toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private void loadFrequencies(String policyPath, List<Integer> freqList) {
        freqList.clear();
        if (!mSysfs.sysfsExists(policyPath)) return;
        String[] freqs = mSysfs.readSysfsArray(policyPath, " ");
        for (String freq : freqs) {
            try {
                freqList.add(Integer.parseInt(freq.trim()));
            } catch (NumberFormatException e) { }
        }
        Collections.sort(freqList);
    }

    private String determineGpuPathPrefix() {
         if (mSysfs.sysfsExists("/sys/kernel/gpu/gpu_governor")) {
             return "/sys/kernel/gpu/";
         } else if (mSysfs.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor")) {
             return "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/";
         } else if (mSysfs.sysfsExists("/sys/class/devfreq/devfreq0/governor")) {
             return "/sys/class/devfreq/devfreq0/";
         }
        return null;
    }

    private String findBlockDevice() {
        String[] blockDevices = {"/sys/block/sda", "/sys/block/sdb", "/sys/block/mmcblk0", "/sys/block/mmcblk1"};
        for (String device : blockDevices) {
            if (mSysfs.sysfsExists(device + "/queue/scheduler")) {
                return device;
            }
        }
        return null;
    }

    private void sendProfileReloadBroadcast() {
    }

    private void showToast(String message) {
        mHandler.post(() -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        mHandler.removeCallbacksAndMessages(null);
        mExecutor.shutdown();
    }
}
