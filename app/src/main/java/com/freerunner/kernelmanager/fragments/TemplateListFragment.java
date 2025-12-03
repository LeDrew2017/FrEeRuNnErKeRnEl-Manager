package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.TemplateAdapter;
import com.freerunner.kernelmanager.models.RootTemplate;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.ArrayList;
import java.util.List;

public class TemplateListFragment extends Fragment implements TemplateAdapter.OnTemplateActionListener {

    private RecyclerView recyclerView;
    private TemplateAdapter adapter;
    private PreferencesManager prefsManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_module_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        prefsManager = PreferencesManager.getInstance(requireContext());

        recyclerView = view.findViewById(R.id.recycler_modules);
        FloatingActionButton fab = view.findViewById(R.id.fab_add_module);

        View toolbar = view.findViewById(R.id.toolbar_modules);
        if (toolbar != null) toolbar.setVisibility(View.GONE);

        adapter = new TemplateAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);

        fab.setOnClickListener(v -> openEditor(null));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadTemplates();
    }

    private void loadTemplates() {
        List<RootTemplate> templates = prefsManager.loadRootTemplates();
        if (templates == null || templates.isEmpty()) {
            createDefaultTemplates();
            templates = prefsManager.loadRootTemplates();
        }

        adapter.setTemplates(templates);
        if (getView() != null) {
            View emptyView = getView().findViewById(R.id.text_no_modules);
            if (emptyView != null) {
                emptyView.setVisibility(templates.isEmpty() ? View.VISIBLE : View.GONE);
            }
        }
    }

    private void createDefaultTemplates() {
        List<RootTemplate> defaults = new ArrayList<>();
        RootTemplate full = new RootTemplate("Full Root");
        full.uid = 0;
        full.gid = 0;
        full.context = "u:r:su:s0";
        full.capabilities = new ArrayList<>();
        defaults.add(full);

        RootTemplate shell = new RootTemplate("Limited Shell");
        shell.uid = 2000;
        shell.gid = 2000;
        shell.context = "u:r:shell:s0";
        defaults.add(shell);

        prefsManager.saveRootTemplates(defaults);
    }

    @Override
    public void onEdit(RootTemplate template) {
        openEditor(template.getName());
    }

    @Override
    public void onDelete(RootTemplate template) {
        List<RootTemplate> list = prefsManager.loadRootTemplates();
        if (list != null) {
            boolean removed = list.removeIf(t -> t.getName().equals(template.getName()));
            if (removed) {
                prefsManager.saveRootTemplates(list);
                loadTemplates();
            }
        }
    }

    private void openEditor(String templateName) {
        TemplateEditorFragment fragment = new TemplateEditorFragment();
        Bundle args = new Bundle();
        if (templateName != null) {
            args.putString("template_name", templateName);
        }
        fragment.setArguments(args);

        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment)
                    .addToBackStack(null)
                    .commit();
        }
    }
}
