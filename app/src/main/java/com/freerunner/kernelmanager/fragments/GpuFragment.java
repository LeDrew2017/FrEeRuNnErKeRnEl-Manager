package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentGpuBinding;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public class GpuFragment extends Fragment {

    private FragmentGpuBinding binding;
    private SysfsReader mSysfs;
    private RootUtils mRootUtils;
    private LogManager mLogManager;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private String mPathModel = null;
    private String mPathGovernor = null;
    private String mPathAvailableGovernors = null;
    private String mPendingGpuGovernor = null;
    private static final int WRITE_VERIFY_DELAY_MS = 100;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentGpuBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentGpuBinding.bind(view);
        mSysfs = SysfsReader.getInstance();
        mRootUtils = RootUtils.getInstance();
        mLogManager = LogManager.getInstance();

        determinePaths();
        loadInitialData();
        setupListeners();
    }

    private void determinePaths() {
        if (mPathGovernor != null) return;

        if (mSysfs.sysfsExists("/sys/kernel/gpu/gpu_governor")) {
            mPathGovernor = "/sys/kernel/gpu/gpu_governor";
            mPathAvailableGovernors = "/sys/kernel/gpu/gpu_available_governor";
            mPathModel = "/sys/kernel/gpu/gpu_model";
        } else if (mSysfs.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor")) {
            mPathGovernor = "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor";
            mPathAvailableGovernors = "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/available_governors";
            mPathModel = "/sys/kernel/gpu/gpu_model";
        } else if (mSysfs.sysfsExists("/sys/class/devfreq/devfreq0/governor")) {
            mPathGovernor = "/sys/class/devfreq/devfreq0/governor";
            mPathAvailableGovernors = "/sys/class/devfreq/devfreq0/available_governors";
            mPathModel = "/sys/kernel/gpu/gpu_model";
        } else {
             mPathGovernor = null;
             mPathAvailableGovernors = null;
             mPathModel = "/sys/kernel/gpu/gpu_model";
             return;
        }

        if (mPathModel == null || !mSysfs.sysfsExists(mPathModel)) {
             mPathModel = "/sys/kernel/gpu/gpu_model";
        }
    }

    private void loadInitialData() {
        mExecutor.submit(() -> {
            String model = (mPathModel != null && mSysfs.sysfsExists(mPathModel)) ?
                           mSysfs.readSysfs(mPathModel) : getString(R.string.na);

            String currentGov = "";
            String[] availableGovs = new String[0];
            boolean governorControlExists = mPathGovernor != null && mPathAvailableGovernors != null;

            if (governorControlExists) {
                String governorContent = mSysfs.readSysfs(mPathGovernor).trim();
                currentGov = extractCurrentValue(governorContent);

                String rawAvailableGovs = mSysfs.readSysfs(mPathAvailableGovernors);
                if (!rawAvailableGovs.isEmpty()) {
                    availableGovs = rawAvailableGovs.trim().split("\\s+");
                } else {
                    availableGovs = new String[]{currentGov};
                    governorControlExists = false;
                }
            }

            final String finalCurrentGov = currentGov;
            final String[] finalAvailableGovs = availableGovs;
            final boolean finalControlsExist = governorControlExists;

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;
                binding.textGpuVendor.setText(R.string.gpu_vendor);
                binding.textGpuModel.setText(getString(R.string.gpu_model_format, model));
                binding.textGpuApi.setText(R.string.gpu_api);

                if (binding.cardGpuControls != null) {
                    binding.cardGpuControls.setVisibility(finalControlsExist ? View.VISIBLE : View.GONE);
                    if (finalControlsExist) {
                        setupSpinner(binding.spinnerGpuGovernor, finalAvailableGovs, finalCurrentGov);
                        if (binding.buttonApplyGpu != null) {
                            binding.buttonApplyGpu.setEnabled(false);
                        }
                    }
                }
            });
        });
    }

    private void setupListeners() {
    if (mPathGovernor != null && binding.spinnerGpuGovernor != null) {
        binding.spinnerGpuGovernor.setOnItemClickListener((parent, view, position, id) -> {
            if (!isAdded() || binding == null) return;

            String selectedGov = (String) parent.getItemAtPosition(position);

            mSysfs.clearCache(mPathGovernor);
            String currentSystemGovFull = mSysfs.readSysfs(mPathGovernor).trim();
            String currentSystemGov = extractCurrentValue(currentSystemGovFull);

            boolean govsDiffer = !selectedGov.equalsIgnoreCase(currentSystemGov);

            if (govsDiffer) {
                mPendingGpuGovernor = selectedGov;
                if (binding.buttonApplyGpu != null) {
                    binding.buttonApplyGpu.setEnabled(true);
                }
            } else {
                mPendingGpuGovernor = null;
                if (binding.buttonApplyGpu != null) {
                    binding.buttonApplyGpu.setEnabled(false);
                }
            }
        });

        if (binding.buttonApplyGpu != null) {
            binding.buttonApplyGpu.setOnClickListener(v -> {
                if (!isAdded() || binding == null) return;
                applyGpuGovernorChange();
            });
            binding.buttonApplyGpu.setEnabled(false);
        }
    } else {
        if (binding.spinnerGpuGovernor != null) binding.spinnerGpuGovernor.setEnabled(false);
        if (binding.buttonApplyGpu != null) binding.buttonApplyGpu.setEnabled(false);
    }
}

    private void applyGpuGovernorChange() {
        if (mPendingGpuGovernor != null && mPathGovernor != null) {
            applySettingAndVerify(mPathGovernor, mPendingGpuGovernor,
                getString(R.string.toast_gpu_governor_set, mPendingGpuGovernor),
                getString(R.string.error_failed_apply));
            mPendingGpuGovernor = null;
        } else {
            if (binding.buttonApplyGpu != null) binding.buttonApplyGpu.setEnabled(false);
        }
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
            boolean writeSuccess = mRootUtils.executeWriteCommand(path, value);

            if (!writeSuccess) {
                showToast(failureMessage + " (Write Error)");
                mHandler.post(() -> {
                    if (!isAdded() || binding == null) return;
                    if (binding.buttonApplyGpu != null) {
                        binding.buttonApplyGpu.setEnabled(false);
                    }
                });
                return;
            }

            boolean verified = false;
            String readValue = "";
            String expectedValue = value.trim();
            try {
                Thread.sleep(WRITE_VERIFY_DELAY_MS);
                mSysfs.clearCache(path);
                readValue = mSysfs.readSysfs(path).trim();
                String currentActive = extractCurrentValue(readValue);
                verified = currentActive.equalsIgnoreCase(expectedValue);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                 mSysfs.clearCache(path);
                 readValue = mSysfs.readSysfs(path).trim();
                 String currentActive = extractCurrentValue(readValue);
                 verified = currentActive.equalsIgnoreCase(expectedValue);
            } catch (Exception e) {
            }

            final boolean finalVerified = verified;

            mHandler.post(() -> {
                 if (!isAdded() || binding == null) return;
                 if (finalVerified) {
                     showToast(successMessage);
                     mPendingGpuGovernor = null;
                     if (binding.buttonApplyGpu != null) {
                         binding.buttonApplyGpu.setEnabled(false);
                     }
                 } else {
                     showToast(failureMessage + " (Verification Failed)");
                 }
             });
        });
    }

    private void setupSpinner(AutoCompleteTextView spinner, String[] items, String current) {
        if (items == null || items.length == 0 || getContext() == null) {
            spinner.setEnabled(false);
            spinner.setText(getString(R.string.na), false);
            return;
        }
        spinner.setEnabled(true);

        List<String> uniqueItems = new ArrayList<>(Arrays.asList(items));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), android.R.layout.simple_spinner_dropdown_item, uniqueItems);
        spinner.setAdapter(adapter);
        spinner.setText(current != null && !current.isEmpty() ? current : getString(R.string.na), false);
    }

    private String extractCurrentValue(String line) {
        if (line == null || line.isEmpty()) return "";
        Matcher matcher = Pattern.compile("\\[(.*?)\\]").matcher(line);
        if (matcher.find() && matcher.groupCount() >= 1) {
            return matcher.group(1).trim();
        }
        String[] parts = line.split("\\s+");
        return parts.length > 0 ? parts[0].trim() : "";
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
        try {
            if (!mExecutor.awaitTermination(500, TimeUnit.MILLISECONDS)) {
                mExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
