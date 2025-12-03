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
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.databinding.FragmentProfileEditorBinding;
import com.freerunner.kernelmanager.models.RootTemplate;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class TemplateEditorFragment extends Fragment {

    private FragmentProfileEditorBinding binding;
    private PreferencesManager prefsManager;
    private RootTemplate currentTemplate;
    private boolean isEditing = false;
    private String originalName = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefsManager = PreferencesManager.getInstance(requireContext());

        if (getArguments() != null && getArguments().containsKey("template_name")) {
            String name = getArguments().getString("template_name");
            loadTemplate(name);
        } else {
            currentTemplate = new RootTemplate("");
            isEditing = false;
        }

        setupListeners();
    }

    private void loadTemplate(String name) {
        List<RootTemplate> templates = prefsManager.loadRootTemplates();
        for (RootTemplate t : templates) {
            if (t.getName().equals(name)) {
                currentTemplate = t;
                originalName = name;
                isEditing = true;
                populateUi();
                return;
            }
        }
        currentTemplate = new RootTemplate("");
    }

    private void populateUi() {
        binding.inputProfileName.setText(currentTemplate.getName());
        binding.inputUid.setText(String.valueOf(currentTemplate.uid));
        binding.inputGid.setText(String.valueOf(currentTemplate.gid));
        binding.inputContext.setText(currentTemplate.context);

        if (currentTemplate.groups != null) {
            binding.inputGroups.setText(joinIntegers(currentTemplate.groups));
        }

        if (currentTemplate.capabilities != null) {
            binding.inputCapabilities.setText(joinIntegers(currentTemplate.capabilities));
        }

        binding.inputNamespace.setText(String.valueOf(currentTemplate.namespace));

        if ("Full Root".equals(currentTemplate.getName()) || "Limited Shell".equals(currentTemplate.getName())) {
             binding.inputProfileName.setEnabled(false);
        }
    }

    private void setupListeners() {
        binding.buttonSaveProfile.setOnClickListener(v -> saveTemplate());
        binding.toolbarProfileEditor.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
        binding.toolbarProfileEditor.setTitle(isEditing ? "Edit Template" : "New Template");
    }

    private void saveTemplate() {
        String name = binding.inputProfileName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            binding.inputProfileName.setError("Name required");
            return;
        }

        currentTemplate.setName(name);
        currentTemplate.uid = parseIntSafe(binding.inputUid.getText().toString(), 0);
        currentTemplate.gid = parseIntSafe(binding.inputGid.getText().toString(), 0);
        currentTemplate.context = binding.inputContext.getText().toString();
        currentTemplate.groups = parseIntegers(binding.inputGroups.getText().toString());
        currentTemplate.capabilities = parseIntegers(binding.inputCapabilities.getText().toString());
        currentTemplate.namespace = parseIntSafe(binding.inputNamespace.getText().toString(), 0);

        List<RootTemplate> allTemplates = prefsManager.loadRootTemplates();
        if (allTemplates == null) allTemplates = new ArrayList<>();

        if (isEditing && originalName != null) {
            allTemplates.removeIf(t -> t.getName().equals(originalName));
        } else {
            for (RootTemplate t : allTemplates) {
                if (t.getName().equals(name)) {
                    Toast.makeText(getContext(), "Template name already exists", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        }

        allTemplates.add(currentTemplate);
        prefsManager.saveRootTemplates(allTemplates);

        Toast.makeText(getContext(), "Template Saved", Toast.LENGTH_SHORT).show();
        getParentFragmentManager().popBackStack();
    }

    private int parseIntSafe(String value, int def) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return def;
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
