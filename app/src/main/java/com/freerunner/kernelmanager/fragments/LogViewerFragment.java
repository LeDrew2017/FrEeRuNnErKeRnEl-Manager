package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.freerunner.kernelmanager.databinding.FragmentLogViewerBinding;
import com.freerunner.kernelmanager.utils.RootUtils;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LogViewerFragment extends Fragment {

    private FragmentLogViewerBinding binding;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private boolean isLoading = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLogViewerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupToolbar();
        setupListeners();
        refreshLogs("all");
    }

    private void setupToolbar() {
        if (binding.toolbar != null) {
            binding.toolbar.setTitle("Superuser Logs");
            binding.toolbar.setNavigationOnClickListener(v -> {
                if (getActivity() != null) getActivity().onBackPressed();
            });
            binding.toolbar.inflateMenu(com.freerunner.kernelmanager.R.menu.menu_save_profile);
            binding.toolbar.setOnMenuItemClickListener(item -> {
                refreshLogs(getSelectedFilter());
                return true;
            });
        }
    }

    private void setupListeners() {
        binding.chipGroupFilter.setOnCheckedChangeListener((group, checkedId) -> {
            String filter;
            if (checkedId == binding.chipAllow.getId()) filter = "allow";
            else if (checkedId == binding.chipDeny.getId()) filter = "deny";
            else filter = "all";
            refreshLogs(filter);
        });

        binding.swipeRefresh.setOnRefreshListener(() -> refreshLogs(getSelectedFilter()));

        binding.fabClearLogs.setOnClickListener(v -> clearLogs());
    }

    private String getSelectedFilter() {
        int id = binding.chipGroupFilter.getCheckedChipId();
        if (id == binding.chipAllow.getId()) return "allow";
        if (id == binding.chipDeny.getId()) return "deny";
        return "all";
    }

    private void refreshLogs(String filter) {
        if (isLoading) return;
        isLoading = true;
        binding.swipeRefresh.setRefreshing(true);

        executor.submit(() -> {
            StringBuilder logBuilder = new StringBuilder();
            String dmesgCmd = "dmesg | grep -i 'KernelSU'";
            String rawLogs = RootUtils.getInstance().executeCommand(dmesgCmd);
            String[] lines = rawLogs.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;

                boolean isAllow = line.contains("allow");
                boolean isDeny = line.contains("deny") || line.contains("reject");

                if (filter.equals("allow") && !isAllow) continue;
                if (filter.equals("deny") && !isDeny) continue;

                logBuilder.append(line).append("\n\n");
            }

            if (logBuilder.length() == 0) {
                logBuilder.append("No logs found matching filter: ").append(filter);
            }

            final String finalLog = logBuilder.toString();

            uiHandler.post(() -> {
                if (binding != null) {
                    binding.textLogContent.setText(finalLog);
                    binding.swipeRefresh.setRefreshing(false);
                    binding.scrollView.scrollTo(0, 0);
                }
                isLoading = false;
            });
        });
    }

    private void clearLogs() {
        executor.submit(() -> {
            RootUtils.getInstance().executeCommand("dmesg -C");
            uiHandler.post(() -> {
                refreshLogs(getSelectedFilter());
            });
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        executor.shutdown();
    }
}
