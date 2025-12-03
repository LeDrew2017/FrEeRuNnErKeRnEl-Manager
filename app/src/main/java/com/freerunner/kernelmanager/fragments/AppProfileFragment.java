package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.freerunner.kernelmanager.databinding.FragmentAppProfileBinding;
import com.freerunner.kernelmanager.utils.Natives;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AppProfileFragment extends Fragment {

    private FragmentAppProfileBinding binding;
    private String packageName;
    private int uid;
    private Natives.Profile currentProfile;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentAppProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        if (getArguments() != null) {
            packageName = getArguments().getString("package_name");
            uid = getArguments().getInt("uid", 0);
        }

        setupListeners();
        loadProfile();
    }

    private void loadProfile() {
        currentProfile = Natives.getAppProfile(packageName, uid);

        if (currentProfile == null) {
            currentProfile = new Natives.Profile(packageName);
            currentProfile.currentUid = uid;
        }

        binding.switchAllowRoot.setChecked(currentProfile.allowSu);
        binding.switchRootUseDefault.setChecked(currentProfile.rootUseDefault);

        binding.inputUid.setText(String.valueOf(currentProfile.uid));
        binding.inputGid.setText(String.valueOf(currentProfile.gid));
        binding.inputGroups.setText(joinIntegers(currentProfile.groups));
        binding.inputCapabilities.setText(joinIntegers(currentProfile.capabilities));
        binding.inputContext.setText(currentProfile.context);
        binding.inputNamespace.setText(String.valueOf(currentProfile.namespace));

        binding.switchNonRootUseDefault.setChecked(currentProfile.nonRootUseDefault);
        binding.switchUmountModules.setChecked(currentProfile.umountModules);

        updateVisibility();
    }

    private void setupListeners() {
        binding.btnSave.setOnClickListener(v -> saveProfile());

        binding.switchAllowRoot.setOnCheckedChangeListener((v, isChecked) -> {
            currentProfile.allowSu = isChecked;
            updateVisibility();
        });

        binding.switchRootUseDefault.setOnCheckedChangeListener((v, isChecked) -> {
            currentProfile.rootUseDefault = isChecked;
            updateVisibility();
        });

        binding.switchNonRootUseDefault.setOnCheckedChangeListener((v, isChecked) -> {
            currentProfile.nonRootUseDefault = isChecked;
            updateVisibility();
        });
    }

    private void updateVisibility() {
        boolean isRoot = binding.switchAllowRoot.isChecked();
        boolean useDefaultRoot = binding.switchRootUseDefault.isChecked();
        boolean useDefaultNonRoot = binding.switchNonRootUseDefault.isChecked();

        binding.containerRootSettings.setVisibility(isRoot ? View.VISIBLE : View.GONE);
        binding.containerNonRootSettings.setVisibility(isRoot ? View.GONE : View.VISIBLE);

        setEnableRecursively(binding.containerRootCustom, !useDefaultRoot);
        setEnableRecursively(binding.containerNonRootCustom, !useDefaultNonRoot);
    }

    private void saveProfile() {
        try {
            currentProfile.allowSu = binding.switchAllowRoot.isChecked();

            if (currentProfile.allowSu) {
                currentProfile.rootUseDefault = binding.switchRootUseDefault.isChecked();
                if (!currentProfile.rootUseDefault) {
                    currentProfile.uid = parseIntSafe(binding.inputUid.getText().toString(), 0);
                    currentProfile.gid = parseIntSafe(binding.inputGid.getText().toString(), 0);
                    currentProfile.groups = parseIntegers(binding.inputGroups.getText().toString());
                    currentProfile.capabilities = parseIntegers(binding.inputCapabilities.getText().toString());
                    currentProfile.context = binding.inputContext.getText().toString();
                    currentProfile.namespace = parseIntSafe(binding.inputNamespace.getText().toString(), 0);
                }
            } else {
                currentProfile.nonRootUseDefault = binding.switchNonRootUseDefault.isChecked();
                if (!currentProfile.nonRootUseDefault) {
                    currentProfile.umountModules = binding.switchUmountModules.isChecked();
                }
            }

            if (Natives.setAppProfile(currentProfile)) {
                Toast.makeText(getContext(), "Profile Saved", Toast.LENGTH_SHORT).show();
                getParentFragmentManager().popBackStack();
            } else {
                Toast.makeText(getContext(), "Failed to save profile", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private List<Integer> parseIntegers(String text) {
        List<Integer> list = new ArrayList<>();
        if (TextUtils.isEmpty(text)) return list;
        for (String s : text.split(",")) {
            try {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) list.add(Integer.parseInt(trimmed));
            } catch (NumberFormatException ignored) {}
        }
        return list;
    }

    private String joinIntegers(List<Integer> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i));
            if (i < list.size() - 1) sb.append(", ");
        }
        return sb.toString();
    }

    private int parseIntSafe(String value, int def) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private void setEnableRecursively(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                setEnableRecursively(group.getChildAt(i), enabled);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
