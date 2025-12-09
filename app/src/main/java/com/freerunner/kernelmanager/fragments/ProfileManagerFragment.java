package com.freerunner.kernelmanager.fragments;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.ProfileManagerAdapter;
import com.freerunner.kernelmanager.databinding.FragmentProfileManagerBinding;
import com.freerunner.kernelmanager.models.SystemProfile;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.freerunner.kernelmanager.utils.ProfileApplier;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ProfileManagerFragment extends Fragment implements ProfileManagerAdapter.OnProfileInteractionListener {

    private FragmentProfileManagerBinding binding;
    private PreferencesManager mPrefsManager;
    private LogManager mLogManager;
    private RootUtils mRootUtils;
    private SysfsReader mSysfs;
    private ProfileManagerAdapter mAdapter;
    private Map<String, SystemProfile> mCustomProfiles;
    private ExecutorService mExecutor;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private BroadcastReceiver mScreenStateReceiver;
    private boolean mIsReceiverRegistered = false;

    private int mUnsafeMinFreq = -1;
    private int mSafeMinFreq = 442000;

    private String mUnsafeGov = null;
    private String mSafeGov = "schedutil";

    private static final String POLICY0_MIN_PATH = "/sys/devices/system/cpu/cpufreq/policy0/scaling_min_freq";
    private static final String POLICY0_GOV_PATH = "/sys/devices/system/cpu/cpufreq/policy0/scaling_governor";
    private static final String POLICY0_FREQS_PATH = "/sys/devices/system/cpu/cpufreq/policy0/scaling_available_frequencies";
    private static final String POLICY0_AVAIL_GOVS = "/sys/devices/system/cpu/cpufreq/policy0/scaling_available_governors";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileManagerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mPrefsManager = PreferencesManager.getInstance(requireContext());
        mLogManager = LogManager.getInstance();
        mRootUtils = RootUtils.getInstance();
        mSysfs = SysfsReader.getInstance();

        if (mExecutor == null || mExecutor.isShutdown()) {
            mExecutor = Executors.newSingleThreadExecutor();
        }

        setupToolbar();
        setupRecyclerView();
        setupListeners();
        setupScreenStateReceiver();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadProfiles();
    }

    private void setupToolbar() {
        binding.toolbarProfileManager.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
    }

    private void setupRecyclerView() {
        mCustomProfiles = mPrefsManager.loadCustomProfiles();
        mAdapter = new ProfileManagerAdapter(mCustomProfiles, this);
        binding.recyclerViewProfiles.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerViewProfiles.setAdapter(mAdapter);
    }

    private void setupListeners() {
        binding.fabAddProfile.setOnClickListener(v -> navigateToEditor(null));
    }

    private void loadProfiles() {
        mExecutor.submit(() -> {
            mCustomProfiles = mPrefsManager.loadCustomProfiles();
            String activeProfile = mPrefsManager.getActiveProfileName();

            String freqs = mSysfs.readSysfs(POLICY0_FREQS_PATH);
            if (!freqs.isEmpty()) {
                String[] parts = freqs.split(" ");
                if (parts.length > 0) {
                    try {
                        mSafeMinFreq = Integer.parseInt(parts[0].trim());
                    } catch (Exception e) {
                    }
                }
            }

            String[] availGovs = mSysfs.readSysfsArray(POLICY0_AVAIL_GOVS, " ");
            if (availGovs.length > 0) {
                List<String> govList = Arrays.asList(availGovs);
                if (govList.contains("powersave")) mSafeGov = "powersave";
                else if (govList.contains("schedutil")) mSafeGov = "schedutil";
                else if (govList.contains("interactive")) mSafeGov = "interactive";
                else mSafeGov = govList.get(0);
            }

            mHandler.post(() -> {
                if (mAdapter != null) {
                    mAdapter.setActiveProfile(activeProfile);
                    mAdapter.updateProfiles(mCustomProfiles);
                }
            });
        });
    }

    private void setupScreenStateReceiver() {
        mScreenStateReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || intent.getAction() == null) return;
                String action = intent.getAction();

                boolean protectionNeeded = (mUnsafeMinFreq > 0) || (mUnsafeGov != null);
                if (!protectionNeeded) return;

                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    mExecutor.submit(() -> {
                        if (mUnsafeMinFreq > 0) {
                            mRootUtils.writeToFile(POLICY0_MIN_PATH, String.valueOf(mSafeMinFreq));
                        }
                        if (mUnsafeGov != null) {
                            mRootUtils.writeToFile(POLICY0_GOV_PATH, mSafeGov);
                        }
                    });
                } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    mExecutor.submit(() -> {
                        if (mUnsafeMinFreq > 0) {
                            mRootUtils.writeToFile(POLICY0_MIN_PATH, String.valueOf(mUnsafeMinFreq));
                        }
                        if (mUnsafeGov != null) {
                            mRootUtils.writeToFile(POLICY0_GOV_PATH, mUnsafeGov);
                        }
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

    @Override
    public void onProfileClicked(SystemProfile profile) {
        navigateToEditor(profile.getName());
    }

    @Override
    public void onProfileApplyClicked(SystemProfile profile) {
        if (getContext() == null) return;

        int minFreq = 0;
        if (profile.getCpuSettings() != null && profile.getCpuSettings().getPolicy0() != null) {
            minFreq = profile.getCpuSettings().getPolicy0().getMin_freq();
        }
        if (minFreq > 520000) {
            mUnsafeMinFreq = minFreq;
        } else {
            mUnsafeMinFreq = -1;
        }

        String gov = null;
        if (profile.getCpuSettings() != null && profile.getCpuSettings().getPolicy0() != null) {
            gov = profile.getCpuSettings().getPolicy0().getGovernor();
        }
        if (gov != null && !gov.equals(mSafeGov)) {
            mUnsafeGov = gov;
        } else {
            mUnsafeGov = null;
        }

        if (mUnsafeMinFreq > 0 || mUnsafeGov != null) {
            registerProtection();
        } else {
            unregisterProtection();
        }

        Toast.makeText(getContext(), "Applying: " + profile.getName(), Toast.LENGTH_SHORT).show();

        mExecutor.submit(() -> {
            boolean success = ProfileApplier.applyProfile(profile, getContext());

            mHandler.post(() -> {
                if (isAdded() && success) {
                    mPrefsManager.saveCurrentSettingsAsBootProfile(profile);
                    mPrefsManager.setActiveProfileName(profile.getName());
                    mAdapter.setActiveProfile(profile.getName());
                    mAdapter.notifyDataSetChanged();
                    Toast.makeText(getContext(), profile.getName() + " applied and set for boot!", Toast.LENGTH_SHORT).show();
                } else if (isAdded()) {
                    Toast.makeText(getContext(), "Failed to apply " + profile.getName(), Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    @Override
    public void onProfileEditClicked(SystemProfile profile) {
        if (getContext() == null) return;
        final EditText input = createProfileNameEditText();
        input.setText(profile.getName());

        new AlertDialog.Builder(getContext())
            .setTitle(R.string.profile_edit_name_title)
            .setView(createDialogLayout(input))
            .setPositiveButton(R.string.dialog_save, (dialog, which) -> {
                String newName = input.getText().toString().trim();
                if (newName.isEmpty()) {
                    showToast(getString(R.string.profile_name_empty_toast));
                    return;
                }
                if (!newName.equals(profile.getName()) && mCustomProfiles.containsKey(newName)) {
                    showToast(getString(R.string.profile_name_exists));
                    return;
                }

                SystemProfile p = mCustomProfiles.remove(profile.getName());

                SystemProfile newProfile = new SystemProfile.Builder()
                        .setName(newName)
                        .setType(p.getType())
                        .setCpuSettings(p.getCpuSettings())
                        .setGpuSettings(p.getGpuSettings())
                        .setMemorySettings(p.getMemorySettings())
                        .build();
                mCustomProfiles.put(newName, newProfile);

                if (profile.getName().equals(mPrefsManager.getActiveProfileName())) {
                    mPrefsManager.setActiveProfileName(newName);
                }

                saveProfilesAndReload();
                showToast(getString(R.string.profile_renamed, newName));
            })
            .setNegativeButton(R.string.dialog_cancel, null)
            .show();
    }

    @Override
    public void onProfileDeleteClicked(SystemProfile profile) {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
            .setTitle(R.string.delete_profile_q)
            .setMessage(getString(R.string.delete_profile_message, profile.getName()))
            .setPositiveButton(R.string.dialog_delete, (dialog, which) -> {
                mCustomProfiles.remove(profile.getName());

                if (profile.getName().equals(mPrefsManager.getActiveProfileName())) {
                    mPrefsManager.setActiveProfileName(null);
                }

                saveProfilesAndReload();
                showToast(getString(R.string.profile_deleted, profile.getName()));
            })
            .setNegativeButton(R.string.dialog_cancel, null)
            .show();
    }

    private void saveProfilesAndReload() {
    mExecutor.submit(() -> {
        mPrefsManager.saveCustomProfiles(mCustomProfiles);
        mHandler.post(() -> {
            if (mAdapter != null) {
                mAdapter.setActiveProfile(mPrefsManager.getActiveProfileName());
                mAdapter.updateProfiles(mCustomProfiles);
            }
        });
    });
}

    private void navigateToEditor(String profileName) {
        if (getActivity() != null) {
            ProfileEditorFragment editorFragment = ProfileEditorFragment.newInstance(profileName);
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, editorFragment)
                    .addToBackStack(null)
                    .commit();
        }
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
        unregisterProtection();
        binding = null;
        mHandler.removeCallbacksAndMessages(null);
        if (mExecutor != null) {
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
}
