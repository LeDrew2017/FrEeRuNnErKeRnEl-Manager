package com.freerunner.kernelmanager.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.WebUIActivity;
import com.freerunner.kernelmanager.adapters.ModuleAdapter;
import com.freerunner.kernelmanager.databinding.FragmentModuleListBinding;
import com.freerunner.kernelmanager.dialogs.ModuleFlashDialog;
import com.freerunner.kernelmanager.models.Module;
import com.freerunner.kernelmanager.utils.ModuleUtils;
import com.freerunner.kernelmanager.utils.RootUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ModuleListFragment extends Fragment implements ModuleAdapter.OnModuleInteractionListener {

    private FragmentModuleListBinding binding;
    private ModuleAdapter mAdapter;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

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
        checkRootStatus();

        binding.fabAddModule.setOnClickListener(v -> mFlashLauncher.launch(new String[]{"application/zip"}));
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshModules();
    }

    private void setupToolbar() {
        binding.toolbarModules.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());
    }

    private void checkRootStatus() {
        mExecutor.submit(() -> {
            boolean hasSukisu = !RootUtils.getInstance().executeCommand("which susfsd").isEmpty()
                    || !RootUtils.getInstance().executeCommand("ksud version | grep -i sukisu").isEmpty();
            boolean hasKsu = !RootUtils.getInstance().executeCommand("which ksud").isEmpty();
            boolean hasMagisk = !RootUtils.getInstance().executeCommand("which magisk").isEmpty();

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;

                if (hasSukisu || hasKsu) {
                    binding.toolbarModules.setSubtitle(hasSukisu ? "Environment: Sukisu Ultra" : "Environment: KernelSU");
                } else if (hasMagisk) {
                    binding.toolbarModules.setSubtitle("Environment: Magisk");
                } else {
                    binding.toolbarModules.setSubtitle("Environment: Unknown");
                }
            });
        });
    }

    private void setupRecyclerView() {
        mAdapter = new ModuleAdapter(this);
        binding.recyclerModules.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerModules.setAdapter(mAdapter);
    }

    private void refreshModules() {
        binding.progressModules.setVisibility(View.VISIBLE);
        mExecutor.submit(() -> {
            List<Module> modules = ModuleUtils.getAllModules();
            mHandler.post(() -> {
                if (isAdded() && binding != null) {
                    mAdapter.updateList(modules);
                    binding.progressModules.setVisibility(View.GONE);
                    binding.textNoModules.setVisibility(modules.isEmpty() ? View.VISIBLE : View.GONE);
                }
            });
        });
    }

    @Override
    public void onToggle(Module module, boolean isEnabled) {
        mExecutor.submit(() -> {
            ModuleUtils.toggleModule(module.getId(), isEnabled);
            mHandler.post(() -> {
                if (isAdded()) {
                    Toast.makeText(getContext(), "Reboot required to apply changes", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    @Override
    public void onUninstall(Module module) {
        mExecutor.submit(() -> {
            ModuleUtils.uninstallModule(module.getId());
            mHandler.post(() -> {
                if (isAdded()) {
                    Toast.makeText(getContext(), "Module marked for removal. Reboot required.", Toast.LENGTH_SHORT).show();
                    refreshModules();
                }
            });
        });
    }

    @Override
    public void onRunScript(Module module) {
        String scriptPath = "/data/adb/modules/" + module.getId() + "/action.sh";
        new ModuleFlashDialog(requireContext(), null, scriptPath).show();
    }

    @Override
    public void onOpenWebUI(Module module) {
        Intent intent = new Intent(getContext(), WebUIActivity.class);
        intent.putExtra(WebUIActivity.EXTRA_MODULE_ID, module.getId());
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        mExecutor.shutdown();
    }
}
