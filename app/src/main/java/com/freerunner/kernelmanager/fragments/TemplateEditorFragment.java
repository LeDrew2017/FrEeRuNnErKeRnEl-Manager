package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.SelectionAdapter;
import com.freerunner.kernelmanager.models.ProfileCapabilities;
import com.freerunner.kernelmanager.models.ProfileGroups;
import com.freerunner.kernelmanager.models.RootTemplate;
import com.freerunner.kernelmanager.models.SelectableItem;
import com.freerunner.kernelmanager.utils.KsuProfileManager;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.google.android.material.appbar.MaterialToolbar;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TemplateEditorFragment extends Fragment {

    private String originalName;
    private EditText inputUid, inputGid, inputContext;
    private RadioGroup radioNamespace;
    private RecyclerView recyclerGroups, recyclerCaps;
    private List<SelectableItem<ProfileGroups>> groupItems;
    private List<SelectableItem<ProfileCapabilities>> capItems;
    private ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_edit_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        executor = Executors.newSingleThreadExecutor();

        if (getArguments() != null) {
            originalName = getArguments().getString("template_name");
        }

        MaterialToolbar toolbar = view.findViewById(R.id.toolbar_edit_profile);
        toolbar.setTitle(originalName == null ? "Create Template" : "Edit Template");
        toolbar.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_save_profile) {
                saveTemplate();
                return true;
            }
            return false;
        });

        inputUid = view.findViewById(R.id.input_uid);
        inputGid = view.findViewById(R.id.input_gid);
        inputContext = view.findViewById(R.id.input_selinux_context);
        radioNamespace = view.findViewById(R.id.radio_group_namespace);
        recyclerGroups = view.findViewById(R.id.recycler_groups);
        recyclerCaps = view.findViewById(R.id.recycler_capabilities);
        view.findViewById(R.id.input_selinux_rules).setVisibility(View.GONE); 

        initSelectionLists();
        if (originalName != null) loadExistingTemplate();
    }

    private void initSelectionLists() {
        groupItems = new ArrayList<>();
        for (ProfileGroups group : ProfileGroups.values()) {
            groupItems.add(new SelectableItem<>(group, group.getDisplay(), group.getDesc()));
        }
        capItems = new ArrayList<>();
        for (ProfileCapabilities cap : ProfileCapabilities.values()) {
            capItems.add(new SelectableItem<>(cap, cap.getDisplay(), cap.getDesc()));
        }
        recyclerGroups.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerCaps.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerGroups.setAdapter(new SelectionAdapter(groupItems));
        recyclerCaps.setAdapter(new SelectionAdapter(capItems));
    }

    private void loadExistingTemplate() {
        List<RootTemplate> templates = PreferencesManager.getInstance(requireContext()).loadRootTemplates();
        for (RootTemplate t : templates) {
            if (t.getName().equals(originalName)) {
                inputUid.setText(String.valueOf(t.getUid()));
                inputGid.setText(String.valueOf(t.getGid()));
                inputContext.setText(t.getContext());
                
                int ns = t.getNamespace();
                if (ns == KsuProfileManager.NAMESPACE_GLOBAL) radioNamespace.check(R.id.radio_ns_global);
                else if (ns == KsuProfileManager.NAMESPACE_INDIVIDUAL) radioNamespace.check(R.id.radio_ns_individual);
                else radioNamespace.check(R.id.radio_ns_inherited);

                for (int gid : t.getGroups()) {
                    for (SelectableItem<ProfileGroups> item : groupItems) {
                        if (item.getItem().getGid() == gid) item.setSelected(true);
                    }
                }
                for (int capId : t.getCapabilities()) {
                    for (SelectableItem<ProfileCapabilities> item : capItems) {
                        if (item.getItem().getCap() == capId) item.setSelected(true);
                    }
                }
                break;
            }
        }
        if (recyclerGroups.getAdapter() != null) recyclerGroups.getAdapter().notifyDataSetChanged();
        if (recyclerCaps.getAdapter() != null) recyclerCaps.getAdapter().notifyDataSetChanged();
    }

    private void saveTemplate() {
        EditText inputName = new EditText(getContext());
        inputName.setInputType(InputType.TYPE_CLASS_TEXT);
        if (originalName != null) inputName.setText(originalName);
        else inputName.setHint("Template Name");

        new AlertDialog.Builder(requireContext())
            .setTitle("Save Template")
            .setView(inputName)
            .setPositiveButton("Save", (d, w) -> {
                String name = inputName.getText().toString().trim();
                if (name.isEmpty()) return;
                performSave(name);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void performSave(String name) {
        try {
            int uid = Integer.parseInt(inputUid.getText().toString().trim());
            int gid = Integer.parseInt(inputGid.getText().toString().trim());
            String context = inputContext.getText().toString().trim();
            
            int ns = KsuProfileManager.NAMESPACE_INHERITED;
            int checkedId = radioNamespace.getCheckedRadioButtonId();
            if (checkedId == R.id.radio_ns_global) ns = KsuProfileManager.NAMESPACE_GLOBAL;
            else if (checkedId == R.id.radio_ns_individual) ns = KsuProfileManager.NAMESPACE_INDIVIDUAL;

            List<Integer> groups = new ArrayList<>();
            for (SelectableItem<ProfileGroups> item : groupItems) if (item.isSelected()) groups.add(item.getItem().getGid());

            List<Integer> caps = new ArrayList<>();
            for (SelectableItem<ProfileCapabilities> item : capItems) if (item.isSelected()) caps.add(item.getItem().getCap());

            RootTemplate newTemplate = new RootTemplate(name, uid, gid, groups, caps, context, ns);
            
            PreferencesManager pm = PreferencesManager.getInstance(requireContext());
            List<RootTemplate> templates = pm.loadRootTemplates();
            
            if (originalName != null) templates.removeIf(t -> t.getName().equals(originalName));
            templates.removeIf(t -> t.getName().equals(name)); 
            
            templates.add(newTemplate);
            pm.saveRootTemplates(templates);
            
            Toast.makeText(getContext(), "Template Saved", Toast.LENGTH_SHORT).show();
            getParentFragmentManager().popBackStack();

        } catch (Exception e) {
            Toast.makeText(getContext(), "Error saving: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) executor.shutdown();
    }
}
