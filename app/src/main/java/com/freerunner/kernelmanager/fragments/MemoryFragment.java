package com.freerunner.kernelmanager.fragments;

import android.app.ProgressDialog;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.Html;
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
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentMemoryBinding;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MemoryFragment extends Fragment {

    private FragmentMemoryBinding binding;
    private SysfsReader mSysfs;
    private RootUtils mRootUtils;
    private LogManager mLogManager;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private String mBlockDevicePath = null;
    private String mPendingIoScheduler = null;
    private String mPendingTcpAlgo = null;

    private int mPendingSwappiness = -1;
    private int mPendingDirtyRatio = -1;
    private int mPendingDirtyBgRatio = -1;
    private int mPendingVfsCachePressure = -1;
    private DebouncedTextWatcher mReadAheadWatcher;

    public static final String VM_SWAPPINESS = "/proc/sys/vm/swappiness";
    public static final String TCP_CONGESTION = "/proc/sys/net/ipv4/tcp_congestion_control";
    public static final String VM_DIRTY_RATIO = "/proc/sys/vm/dirty_ratio";
    public static final String VM_DIRTY_BG_RATIO = "/proc/sys/vm/dirty_background_ratio";
    public static final String VM_VFS_CACHE_PRESSURE = "/proc/sys/vm/vfs_cache_pressure";

    private static final int WRITE_VERIFY_DELAY_MS = 300;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentMemoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentMemoryBinding.bind(view);
        mSysfs = SysfsReader.getInstance();
        mRootUtils = RootUtils.getInstance();
        mLogManager = LogManager.getInstance();

        findBlockDevice();
        loadInitialData();
        setupListeners();
    }

    private void findBlockDevice() {
        if (mBlockDevicePath != null) return;
        String[] blockDevices = {"/sys/block/sda", "/sys/block/sdb", "/sys/block/mmcblk0", "/sys/block/mmcblk1"};
        for (String device : blockDevices) {
            if (mSysfs.sysfsExists(device + "/queue/scheduler")) {
                mBlockDevicePath = device;
                return;
            }
        }
        mBlockDevicePath = null;
    }

    private void loadInitialData() {
        mExecutor.submit(() -> {
            String tcpCongestion = mSysfs.sysfsExists(TCP_CONGESTION) ? mSysfs.readSysfs(TCP_CONGESTION) : "";
            String[] availableTcp = mSysfs.sysfsExists("/proc/sys/net/ipv4/tcp_available_congestion_control") ?
                                    mSysfs.readSysfsArray("/proc/sys/net/ipv4/tcp_available_congestion_control", " ") : new String[0];

            boolean vmPathsExist = mSysfs.sysfsExists(VM_SWAPPINESS);
            int swappiness = vmPathsExist ? mSysfs.readSysfsInt(VM_SWAPPINESS, 60) : -1;
            int dirtyRatio = vmPathsExist ? mSysfs.readSysfsInt(VM_DIRTY_RATIO, 20) : -1;
            int dirtyBgRatio = vmPathsExist ? mSysfs.readSysfsInt(VM_DIRTY_BG_RATIO, 10) : -1;
            int vfsCachePressure = vmPathsExist ? mSysfs.readSysfsInt(VM_VFS_CACHE_PRESSURE, 100) : -1;

            final String currentIoSched;
            final String[] availableIoSched;
            final int readAheadKb;
            if (mBlockDevicePath != null) {
                String schedPath = mBlockDevicePath + "/queue/scheduler";
                String readAheadPath = mBlockDevicePath + "/queue/read_ahead_kb";
                if (mSysfs.sysfsExists(schedPath)) {
                    String currentIoSchedFull = mSysfs.readSysfs(schedPath);
                    currentIoSched = extractCurrentAlgo(currentIoSchedFull);
                    availableIoSched = currentIoSchedFull.trim().replaceAll("\\[|\\]", "").split(" ");
                } else { currentIoSched = ""; availableIoSched = new String[0]; }
                if (mSysfs.sysfsExists(readAheadPath)) {
                    readAheadKb = mSysfs.readSysfsInt(readAheadPath, 0);
                } else { readAheadKb = 0; }
            } else { currentIoSched = ""; availableIoSched = new String[0]; readAheadKb = 0; }

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;

                binding.cardTcpControl.setVisibility(mSysfs.sysfsExists(TCP_CONGESTION) ? View.VISIBLE : View.GONE);
                setupSpinner(binding.spinnerTcpCongestion, availableTcp, tcpCongestion);
                if(binding.buttonApplyTcp != null) binding.buttonApplyTcp.setEnabled(false);

                binding.cardIoScheduler.setVisibility(mBlockDevicePath != null ? View.VISIBLE : View.GONE);
                if (mBlockDevicePath != null) {
                    setupSpinner(binding.spinnerIoScheduler, availableIoSched, currentIoSched);
                    binding.editIoReadAhead.setText(String.valueOf(readAheadKb));
                    if(binding.buttonApplyIo != null) binding.buttonApplyIo.setEnabled(false);
                }

                binding.cardVmAdvanced.setVisibility(vmPathsExist ? View.VISIBLE : View.GONE);
                if (vmPathsExist) {
                    binding.labelSwappiness.setText(getString(R.string.vm_swappiness, swappiness));
                    binding.seekbarSwappiness.setProgress(swappiness);
                    binding.seekbarSwappiness.setEnabled(true);

                    binding.labelVmDirtyRatio.setText(getString(R.string.vm_dirty_ratio_label, dirtyRatio));
                    binding.seekbarVmDirtyRatio.setProgress(dirtyRatio);
                    binding.seekbarVmDirtyRatio.setEnabled(true);

                    binding.labelVmDirtyBgRatio.setText(getString(R.string.vm_dirty_bg_ratio_label, dirtyBgRatio));
                    binding.seekbarVmDirtyBgRatio.setProgress(dirtyBgRatio);
                    binding.seekbarVmDirtyBgRatio.setEnabled(true);

                    binding.labelVmVfsCache.setText(getString(R.string.vm_vfs_cache_pressure_label, vfsCachePressure));
                    binding.seekbarVmVfsCache.setMax(200);
                    binding.seekbarVmVfsCache.setProgress(vfsCachePressure);
                    binding.seekbarVmVfsCache.setEnabled(true);

                    if (binding.buttonApplyVm != null) binding.buttonApplyVm.setEnabled(false);
                } else {
                    binding.seekbarSwappiness.setEnabled(false);
                    binding.seekbarVmDirtyRatio.setEnabled(false);
                    binding.seekbarVmDirtyBgRatio.setEnabled(false);
                    binding.seekbarVmVfsCache.setEnabled(false);
                    if (binding.buttonApplyVm != null) binding.buttonApplyVm.setEnabled(false);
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
        spinner.setText(current != null ? current : getString(R.string.na), false);
    }

    private String extractCurrentAlgo(String line) {
        if (line == null || line.isEmpty()) return "";
        Matcher matcher = Pattern.compile("\\[(.*?)\\]").matcher(line);
        if (matcher.find() && matcher.groupCount() >= 1) { return matcher.group(1); }
        String[] parts = line.split(" ");
        return parts.length > 0 ? parts[0].trim() : "";
    }

    private void setupListeners() {
        if (mSysfs.sysfsExists(TCP_CONGESTION)) {
    binding.spinnerTcpCongestion.setOnItemClickListener((parent, view, position, id) -> {
        if (!isAdded() || binding == null) return;
        String selectedAlgo = (String) parent.getItemAtPosition(position);
        mSysfs.clearCache(TCP_CONGESTION);
        String currentSystemAlgo = mSysfs.readSysfs(TCP_CONGESTION).trim();
        boolean algosDiffer = !selectedAlgo.equalsIgnoreCase(currentSystemAlgo);
        mPendingTcpAlgo = algosDiffer ? selectedAlgo : null;
        if (binding.buttonApplyTcp != null) binding.buttonApplyTcp.setEnabled(algosDiffer);
    });
            if (binding.buttonApplyTcp != null) {
        binding.buttonApplyTcp.setOnClickListener(v -> {
            if (!isAdded() || binding == null) return;
            applyTcpAlgoChange();
        });
        binding.buttonApplyTcp.setEnabled(false);
    }
}

        if (mBlockDevicePath != null && mSysfs.sysfsExists(mBlockDevicePath + "/queue/scheduler")) {
        binding.spinnerIoScheduler.setOnItemClickListener((parent, view, position, id) -> {
        if (!isAdded() || binding == null) return;

        String selectedScheduler = "";
        Object selectedItem = parent.getItemAtPosition(position);
        if (selectedItem instanceof String) { selectedScheduler = ((String) selectedItem).trim(); }
        else { return; }
        mSysfs.clearCache(mBlockDevicePath + "/queue/scheduler");
        String currentSystemSchedulerFull = mSysfs.readSysfs(mBlockDevicePath + "/queue/scheduler").trim();
        String currentSystemSchedulerActual = extractCurrentAlgo(currentSystemSchedulerFull);
        boolean schedulersDiffer = !selectedScheduler.equalsIgnoreCase(currentSystemSchedulerActual);
        mPendingIoScheduler = schedulersDiffer ? selectedScheduler : null;
        if (binding.buttonApplyIo != null) binding.buttonApplyIo.setEnabled(schedulersDiffer);
    });
            if (binding.buttonApplyIo != null) {
        binding.buttonApplyIo.setOnClickListener(v -> {
            if (!isAdded() || binding == null) return;
            applyIoSchedulerChange();
        });
        binding.buttonApplyIo.setEnabled(false);
    }
        } else {
             if(binding != null) {
                 binding.spinnerIoScheduler.setEnabled(false);
                 if (binding.buttonApplyIo != null) binding.buttonApplyIo.setEnabled(false);
             }
        }

        if (mBlockDevicePath != null && mSysfs.sysfsExists(mBlockDevicePath + "/queue/read_ahead_kb")) {
        mReadAheadWatcher = new DebouncedTextWatcher(500,
             s -> applySettingAndVerify(mBlockDevicePath + "/queue/read_ahead_kb", s,
                     getString(R.string.toast_readahead_updated),
                     getString(R.string.error_failed_apply))
     );
     binding.editIoReadAhead.addTextChangedListener(mReadAheadWatcher);
        } else {
            if(binding != null) binding.editIoReadAhead.setEnabled(false);
        }

        boolean vmPathsExist = mSysfs.sysfsExists(VM_SWAPPINESS);
        if (vmPathsExist) {
            setupVmSeekBarListener(binding.seekbarSwappiness, binding.labelSwappiness, R.string.vm_swappiness, value -> mPendingSwappiness = value);
            setupVmSeekBarListener(binding.seekbarVmDirtyRatio, binding.labelVmDirtyRatio, R.string.vm_dirty_ratio_label, value -> mPendingDirtyRatio = value);
            setupVmSeekBarListener(binding.seekbarVmDirtyBgRatio, binding.labelVmDirtyBgRatio, R.string.vm_dirty_bg_ratio_label, value -> mPendingDirtyBgRatio = value);
            setupVmSeekBarListener(binding.seekbarVmVfsCache, binding.labelVmVfsCache, R.string.vm_vfs_cache_pressure_label, value -> mPendingVfsCachePressure = value);

            if (binding.buttonApplyVm != null) {
            binding.buttonApplyVm.setOnClickListener(v -> {
                if (!isAdded() || binding == null) return;
                applyVmChanges();
            });
            binding.buttonApplyVm.setEnabled(false);
        }
        } else {
            binding.seekbarSwappiness.setEnabled(false);
            binding.seekbarVmDirtyRatio.setEnabled(false);
            binding.seekbarVmDirtyBgRatio.setEnabled(false);
            binding.seekbarVmVfsCache.setEnabled(false);
            if (binding.buttonApplyVm != null) binding.buttonApplyVm.setEnabled(false);
        }
    }

    private interface VmPendingValueSetter {
        void set(int value);
    }

    private void setupVmSeekBarListener(SeekBar seekBar, TextView label, int labelResId, VmPendingValueSetter setter) {
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && binding != null) {
                    label.setText(getString(labelResId, progress));
                    setter.set(progress);
                    if (binding.buttonApplyVm != null) {
                        binding.buttonApplyVm.setEnabled(true);
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void applyTcpAlgoChange() {
        if (mPendingTcpAlgo != null) {
            applySettingAndVerify(TCP_CONGESTION, mPendingTcpAlgo,
                getString(R.string.toast_tcp_set),
                getString(R.string.error_failed_apply));
            mPendingTcpAlgo = null;
        } else {
            if (binding.buttonApplyTcp != null) binding.buttonApplyTcp.setEnabled(false);
        }
    }

    private void applyIoSchedulerChange() {
        if (mPendingIoScheduler != null && mBlockDevicePath != null) {
            applySettingAndVerify(mBlockDevicePath + "/queue/scheduler", mPendingIoScheduler,
                getString(R.string.toast_io_scheduler_set),
                getString(R.string.error_failed_apply));
             mPendingIoScheduler = null;
        } else {
            if (binding.buttonApplyIo != null) binding.buttonApplyIo.setEnabled(false);
        }
    }

    private void applyVmChanges() {
        boolean appliedSomething = false;

        if (mPendingSwappiness != -1) {
            applySettingAndVerify(VM_SWAPPINESS, String.valueOf(mPendingSwappiness),
                getString(R.string.toast_swappiness_set, mPendingSwappiness),
                getString(R.string.error_failed_apply));
            mPendingSwappiness = -1;
            appliedSomething = true;
        }
        if (mPendingDirtyRatio != -1) {
            applySettingAndVerify(VM_DIRTY_RATIO, String.valueOf(mPendingDirtyRatio),
                getString(R.string.toast_dirtyratio_updated),
                getString(R.string.error_failed_apply));
            mPendingDirtyRatio = -1;
            appliedSomething = true;
        }
        if (mPendingDirtyBgRatio != -1) {
            applySettingAndVerify(VM_DIRTY_BG_RATIO, String.valueOf(mPendingDirtyBgRatio),
                getString(R.string.toast_dirtybg_updated),
                getString(R.string.error_failed_apply));
            mPendingDirtyBgRatio = -1;
            appliedSomething = true;
        }
        if (mPendingVfsCachePressure != -1) {
            applySettingAndVerify(VM_VFS_CACHE_PRESSURE, String.valueOf(mPendingVfsCachePressure),
                getString(R.string.toast_vfscache_updated),
                getString(R.string.error_failed_apply));
            mPendingVfsCachePressure = -1;
            appliedSomething = true;
        }

        if (!appliedSomething) {
             if (binding != null && binding.buttonApplyVm != null) binding.buttonApplyVm.setEnabled(false);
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
        final boolean isIoScheduler = path.endsWith("/queue/scheduler");
        final boolean isTcpAlgo = path.equals(TCP_CONGESTION);
        final boolean isVmParam = path.startsWith("/proc/sys/vm/");

        mExecutor.submit(() -> {
            boolean writeSuccess;
            if (isIoScheduler || isTcpAlgo) {
                writeSuccess = mRootUtils.executeWriteCommand(path, value);
            } else {
                writeSuccess = mRootUtils.writeToFile(path, value);
            }

            if (!writeSuccess) {
                showToast(failureMessage + " (Write Error)");
                mHandler.post(() -> {
                    if (!isAdded() || binding == null) return;
                    if (isIoScheduler && binding.buttonApplyIo != null) binding.buttonApplyIo.setEnabled(false);
                    else if (isTcpAlgo && binding.buttonApplyTcp != null) binding.buttonApplyTcp.setEnabled(false);
                    else if (isVmParam && binding.buttonApplyVm != null) binding.buttonApplyVm.setEnabled(false);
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

                if (isIoScheduler) {
                    verified = extractCurrentAlgo(readValue).equalsIgnoreCase(expectedValue);
                } else {
                    verified = readValue.contains(expectedValue);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                 mSysfs.clearCache(path);
                 readValue = mSysfs.readSysfs(path).trim();
                 if (isIoScheduler) {
                     verified = extractCurrentAlgo(readValue).equalsIgnoreCase(expectedValue);
                 } else {
                     verified = readValue.contains(expectedValue);
                 }
            } catch (Exception e) {
            }

            final boolean finalVerified = verified;

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;
                if (finalVerified) {
                    showToast(successMessage);
                    boolean anyVmPending = mPendingSwappiness != -1 || mPendingDirtyRatio != -1 || mPendingDirtyBgRatio != -1 || mPendingVfsCachePressure != -1;
                    if (isIoScheduler && binding.buttonApplyIo != null) binding.buttonApplyIo.setEnabled(false);
                    else if (isTcpAlgo && binding.buttonApplyTcp != null) binding.buttonApplyTcp.setEnabled(false);
                    else if (isVmParam && binding.buttonApplyVm != null && !anyVmPending) {
                       binding.buttonApplyVm.setEnabled(false);
                    }
                } else {
                    showToast(failureMessage + " (Verification Failed)");
                }
            });
        });
    }

    private void showToast(String message) {
        mHandler.post(() -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private ProgressDialog mProgressDialog;

    private void showProgress(String message) {
        mHandler.post(() -> {
            if (!isAdded() || getActivity() == null) return;
            if (mProgressDialog == null && getContext() != null) {
                mProgressDialog = new ProgressDialog(getContext());
                mProgressDialog.setCancelable(false);
            }
            if (mProgressDialog != null && !mProgressDialog.isShowing()) {
                mProgressDialog.setMessage(message);
                mProgressDialog.show();
            }
        });
    }

    private void hideProgress() {
        mHandler.post(() -> {
            if (!isAdded() || getActivity() == null) return;
            if (mProgressDialog != null && mProgressDialog.isShowing()) {
                mProgressDialog.dismiss();
            }
        });
    }

    @Override
    public void onDestroyView() {
    super.onDestroyView();
    hideProgress();
    if (mReadAheadWatcher != null) {
        mReadAheadWatcher.cleanup();
    }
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

    private class DebouncedTextWatcher implements TextWatcher {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable runnable;
    private final long debounceMs;
    private final ValueChangedCallback callback;
    private String lastValue = "";

    interface ValueChangedCallback {
        void onValueChanged(String s);
    }

    public DebouncedTextWatcher(long debounceMs, ValueChangedCallback callback) {
        this.debounceMs = debounceMs;
        this.callback = callback;
    }

    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

    @Override
    public void afterTextChanged(Editable s) {
        lastValue = s.toString();
        handler.removeCallbacks(runnable);
        runnable = () -> {
            if (isAdded() && binding != null && callback != null) {
                callback.onValueChanged(lastValue);
            }
        };
        handler.postDelayed(runnable, debounceMs);
    }

    public void cleanup() {
        handler.removeCallbacks(runnable);
    }
  }
}
