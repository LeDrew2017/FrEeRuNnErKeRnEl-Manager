package com.freerunner.kernelmanager.fragments;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.ProfileCapabilities;
import com.freerunner.kernelmanager.models.ProfileGroups;
import com.freerunner.kernelmanager.models.RootTemplate;
import com.freerunner.kernelmanager.utils.KsuProfileManager;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.switchmaterial.SwitchMaterial;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppProfileFragment extends Fragment {

    private static final String TAG = "AppProfileFragment";
    private String packageName;
    private String appName;
    private int appUid = -1;
    private boolean isCustomProfile = false;

    private ImageView iconView;
    private TextView nameView, pkgView;
    private SwitchMaterial switchSuperuser, switchUmount;
    private MaterialButtonToggleGroup toggleGroup;
    private LinearLayout layoutProfileSelector;

    private Button btnApplyTemplate;

    private ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MaterialButtonToggleGroup.OnButtonCheckedListener toggleGroupListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_app_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        executor = Executors.newSingleThreadExecutor();

        if (getArguments() != null) {
            packageName = getArguments().getString("package_name");
            appName = getArguments().getString("app_name");
        }

        try {
            if (getContext() != null) {
                appUid = getContext().getPackageManager().getApplicationInfo(packageName, 0).uid;
            }
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Package not found: " + packageName, e);
        }

        setupViews(view);
        initListener();
        loadState();
    }

    private void setupViews(View view) {
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar_app_profile);
        toolbar.setNavigationOnClickListener(v -> {
            if (getActivity() != null) requireActivity().getSupportFragmentManager().popBackStack();
        });

        iconView = view.findViewById(R.id.image_profile_icon);
        nameView = view.findViewById(R.id.text_profile_name);
        pkgView = view.findViewById(R.id.text_profile_pkg);
        switchSuperuser = view.findViewById(R.id.switch_profile_superuser);
        switchUmount = view.findViewById(R.id.switch_profile_umount);
        toggleGroup = view.findViewById(R.id.toggle_group_profile);
        layoutProfileSelector = view.findViewById(R.id.layout_profile_selector);

        btnApplyTemplate = new Button(getContext());
        btnApplyTemplate.setText("Apply Template");
        btnApplyTemplate.setOnClickListener(v -> showTemplateDialog());
        if (layoutProfileSelector != null) {
            layoutProfileSelector.addView(btnApplyTemplate);
        }

        if (appName != null) nameView.setText(appName);
        if (packageName != null) pkgView.setText(packageName);
        loadIcon();
    }

    private void initListener() {
        toggleGroupListener = (group, checkedId, isChecked) -> {
            if (!isChecked) return;

            if (checkedId == R.id.btn_profile_default) {
                restoreToDefault();
            } else if (checkedId == R.id.btn_profile_custom) {
                isCustomProfile = true;
                openEditFragment();
            }
        };
    }

    private void openEditFragment() {
        EditProfileFragment editFragment = new EditProfileFragment();
        Bundle args = new Bundle();
        args.putString("package_name", packageName);
        editFragment.setArguments(args);

        if (getActivity() != null) {
            requireActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, editFragment)
                    .addToBackStack(null)
                    .commit();
        }
    }

    private void showTemplateDialog() {
        if (getContext() == null) return;
        List<RootTemplate> templates = PreferencesManager.getInstance(requireContext()).loadRootTemplates();
        if (templates.isEmpty()) {
            Toast.makeText(getContext(), "No templates created yet", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] names = templates.stream().map(RootTemplate::getName).toArray(String[]::new);

        new AlertDialog.Builder(requireContext())
                .setTitle("Select Template")
                .setItems(names, (dialog, which) -> applyTemplate(templates.get(which)))
                .show();
    }

    private void applyTemplate(RootTemplate template) {
        executor.submit(() -> {
            List<ProfileGroups> groups = new ArrayList<>();
            for (int gid : template.getGroups()) {
                ProfileGroups g = ProfileGroups.fromGid(gid);
                if (g != null) groups.add(g);
            }

            List<ProfileCapabilities> caps = new ArrayList<>();
            for (int cap : template.getCapabilities()) {
                ProfileCapabilities c = ProfileCapabilities.fromCap(cap);
                if (c != null) caps.add(c);
            }

            boolean success = KsuProfileManager.grantCustomRoot(
                    packageName,
                    template.getUid(),
                    template.getGid(),
                    groups,
                    caps,
                    appUid,
                    "",
                    template.getContext(),
                    template.getNamespace(),
                    ""
            );

            mainHandler.post(() -> {
                if (!isAdded()) return;
                if (success) {
                    Toast.makeText(getContext(), "Template Applied: " + template.getName(), Toast.LENGTH_SHORT).show();
                    loadState();
                } else {
                    Toast.makeText(getContext(), "Failed to apply template", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void loadIcon() {
        try {
            if (getContext() != null) {
                PackageManager pm = getContext().getPackageManager();
                Drawable icon = pm.getApplicationIcon(packageName);
                iconView.setImageDrawable(icon);
            }
        } catch (PackageManager.NameNotFoundException | NullPointerException e) {
            iconView.setImageResource(android.R.drawable.sym_def_app_icon);
        }
    }

    private void loadState() {
        executor.submit(() -> {
            Context context = getContext();
            if (context == null) return;

            boolean isRooted = KsuProfileManager.isAppRooted(context, packageName);
            boolean isUmount = KsuProfileManager.isUmountModulesEnabled(context, packageName);

            JSONObject profile = KsuProfileManager.getProfile(context, packageName);
            boolean isCustom = profile != null && !profile.optBoolean("rootUseDefault", true);
            isCustomProfile = isCustom;

            mainHandler.post(() -> {
                if (!isAdded()) return;

                switchSuperuser.setOnCheckedChangeListener(null);
                switchUmount.setOnCheckedChangeListener(null);
                toggleGroup.removeOnButtonCheckedListener(toggleGroupListener);

                switchSuperuser.setChecked(isRooted);
                switchUmount.setChecked(isUmount);
                updateUIForRootState(isRooted, isCustom);

                switchSuperuser.setOnCheckedChangeListener((v, isChecked) -> toggleRoot(isChecked));
                switchUmount.setOnCheckedChangeListener((v, isChecked) -> toggleUmount(isChecked));
                toggleGroup.addOnButtonCheckedListener(toggleGroupListener);
            });
        });
    }

    private void updateUIForRootState(boolean isRooted, boolean isCustom) {
        if (isRooted) {
            layoutProfileSelector.setVisibility(View.VISIBLE);
            int targetId = isCustom ? R.id.btn_profile_custom : R.id.btn_profile_default;
            if (toggleGroup.getCheckedButtonId() != targetId) {
                toggleGroup.check(targetId);
            }
        } else {
            layoutProfileSelector.setVisibility(View.GONE);
            toggleGroup.clearChecked();
        }
    }

    private void toggleRoot(boolean enable) {
        executor.submit(() -> {
            if (appUid == -1) return;

            boolean success;
            if (enable) {
                success = KsuProfileManager.grantRoot(packageName, appUid);
            } else {
                success = KsuProfileManager.revokeRoot(getContext(), packageName);
            }

            mainHandler.post(() -> {
                if (!isAdded()) return;
                if (success) {
                    updateUIForRootState(enable, isCustomProfile);
                } else {
                    switchSuperuser.setOnCheckedChangeListener(null);
                    switchSuperuser.setChecked(!enable);
                    switchSuperuser.setOnCheckedChangeListener((v, isChecked) -> toggleRoot(isChecked));
                    Toast.makeText(getContext(), "Failed to update root permission", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void restoreToDefault() {
        executor.submit(() -> {
            if (appUid == -1) return;
            boolean success = KsuProfileManager.restoreDefaultProfile(packageName, appUid);

            mainHandler.post(() -> {
                if (!isAdded()) return;
                if (success) {
                    isCustomProfile = false;
                    updateUIForRootState(true, false);
                } else {
                    Toast.makeText(getContext(), "Failed to restore default profile", Toast.LENGTH_SHORT).show();
                    toggleGroup.removeOnButtonCheckedListener(toggleGroupListener);
                    toggleGroup.check(R.id.btn_profile_custom);
                    toggleGroup.addOnButtonCheckedListener(toggleGroupListener);
                }
            });
        });
    }

    private void toggleUmount(boolean enable) {
        executor.submit(() -> {
            if (appUid == -1) return;
            boolean success = KsuProfileManager.setUmountModules(getContext(), packageName, enable);

            mainHandler.post(() -> {
                if (!isAdded()) return;
                if (!success) {
                    switchUmount.setOnCheckedChangeListener(null);
                    switchUmount.setChecked(!enable);
                    switchUmount.setOnCheckedChangeListener((v, isChecked) -> toggleUmount(isChecked));
                    Toast.makeText(getContext(), "Failed to update umount setting", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) executor.shutdown();
    }
}
