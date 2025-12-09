package com.freerunner.kernelmanager.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freerunner.kernelmanager.web.WebUIActivity;
import com.freerunner.kernelmanager.adapters.ModuleAdapter;
import com.freerunner.kernelmanager.databinding.FragmentModuleListBinding;
import com.freerunner.kernelmanager.dialogs.ModuleFlashDialog;
import com.freerunner.kernelmanager.managers.ModuleManager.ModuleInfo;
import com.freerunner.kernelmanager.utils.KsuCli;
import com.freerunner.kernelmanager.viewmodels.ModuleViewModel;

public class ModuleListFragment extends Fragment implements ModuleAdapter.OnModuleInteractionListener {

    private FragmentModuleListBinding binding;
    private ModuleAdapter mAdapter;
    private ModuleViewModel viewModel;

    private final ActivityResultLauncher<String[]> mFlashLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    new ModuleFlashDialog(requireContext(), uri, null).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentModuleListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupToolbar();
        setupRecyclerView();

        // Initialize MVVM
        viewModel = new ViewModelProvider(this).get(ModuleViewModel.class);
        setupObservers();

        checkRootStatus();

        binding.fabAddModule.setOnClickListener(v -> mFlashLauncher.launch(new String[]{"application/zip"}));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.loadModules();
        }
    }

    private void setupToolbar() {
        binding.toolbarModules.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
    }

    private void setupRecyclerView() {
        mAdapter = new ModuleAdapter(this);
        binding.recyclerModules.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerModules.setAdapter(mAdapter);
    }

    private void setupObservers() {
        viewModel.modules.observe(getViewLifecycleOwner(), modules -> {
            mAdapter.submitList(modules);
            binding.textNoModules.setVisibility(modules.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.isLoading.observe(getViewLifecycleOwner(), isLoading -> {
            binding.progressModules.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        });

        viewModel.statusMessage.observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.loadModules();
    }

    private void checkRootStatus() {
        new Thread(() -> {
            boolean hasKsu = KsuCli.isKsudAvailable();
            String version = KsuCli.getVersion();

            final String subtitle;
            if (version.toLowerCase().contains("sukisu")) {
                subtitle = "Environment: SukiSU Ultra";
            } else if (hasKsu) {
                subtitle = "Environment: KernelSU";
            } else {
                subtitle = "Environment: Unknown / Legacy";
            }

            if (isAdded() && binding != null) {
                binding.getRoot().post(() -> binding.toolbarModules.setSubtitle(subtitle));
            }
        }).start();
    }

    @Override
    public void onToggle(ModuleInfo module, boolean isEnabled) {
        viewModel.toggleModule(module, isEnabled);
    }

    @Override
    public void onUninstall(ModuleInfo module) {
        viewModel.toggleRemoval(module);
    }

    @Override
    public void onOpenWebUI(ModuleInfo module) {
        if (module.webUiUrl != null) {
            Intent intent = new Intent(getContext(), WebUIActivity.class);
            intent.putExtra(WebUIActivity.EXTRA_MODULE_ID, module.id);
            intent.putExtra(WebUIActivity.EXTRA_MODULE_NAME, module.name);
            startActivity(intent);
        } else {
            Toast.makeText(getContext(), "No WebUI available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
