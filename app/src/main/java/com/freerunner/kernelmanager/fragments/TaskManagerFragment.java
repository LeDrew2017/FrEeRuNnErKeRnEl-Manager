package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.TaskAdapter;
import com.freerunner.kernelmanager.databinding.FragmentTaskManagerBinding;
import com.freerunner.kernelmanager.models.TaskItem;
import com.freerunner.kernelmanager.utils.RootUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class TaskManagerFragment extends Fragment implements TaskAdapter.OnKillListener {

    private FragmentTaskManagerBinding binding;
    private RootUtils mRootUtils;
    private TaskAdapter mAdapter;
    private final List<TaskItem> mTaskList = new ArrayList<>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private ExecutorService mExecutor;

    private static final int REFRESH_DELAY_MS = 2500;
    private boolean mIsFirstLoad = true;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentTaskManagerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentTaskManagerBinding.bind(view);
        mRootUtils = RootUtils.getInstance();

        if (mExecutor == null || mExecutor.isShutdown() || mExecutor.isTerminated()) {
            mExecutor = Executors.newSingleThreadExecutor();
        }

        setupRecyclerView();
        binding.bannerTaskManager.setImageResource(R.drawable.banner_manager);
    }

    private void setupRecyclerView() {
        mAdapter = new TaskAdapter(mTaskList, this);
        binding.taskRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.taskRecyclerView.setAdapter(mAdapter);
    }

    private final Runnable mUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            loadTasks();
            mHandler.postDelayed(this, REFRESH_DELAY_MS);
        }
    };

    private void loadTasks() {
        if (mIsFirstLoad && binding != null) {
            binding.progressBarTasks.setVisibility(View.VISIBLE);
            binding.taskRecyclerView.setVisibility(View.GONE);
        }

        mExecutor.submit(() -> {
            String psOutput = mRootUtils.executeCommand("ps -eo PID,USER,%CPU,%MEM,NAME");
            List<TaskItem> newTasks = new ArrayList<>();
            String[] lines = psOutput.split("\n");

            if (lines.length > 1) {
                for (int i = 1; i < lines.length; i++) {
                    String line = lines[i].trim();
                    String[] parts = line.split("\\s+", 5);

                    if (parts.length == 5) {
                        newTasks.add(new TaskItem(parts[0], parts[1], parts[2], parts[3], parts[4]));
                    }
                }
            }

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;
                mAdapter.updateTasks(newTasks);
                if (mIsFirstLoad) {
                    binding.progressBarTasks.setVisibility(View.GONE);
                    binding.taskRecyclerView.setVisibility(View.VISIBLE);
                    mIsFirstLoad = false;
                }
            });
        });
    }

    @Override
    public void onKillProcess(String pid, String name) {
        if (getContext() == null) return;

        new AlertDialog.Builder(getContext())
                .setTitle(R.string.task_manager_kill_process)
                .setMessage(getString(R.string.task_manager_kill_message, name, pid))
                .setPositiveButton(R.string.task_manager_kill_button, (dialog, which) -> {
                    mExecutor.submit(() -> {
                        mRootUtils.executeCommand("kill -9 " + pid);
                        mHandler.post(() -> {
                            showToast("Process " + name + " (PID: " + pid + ") killed.");
                            mHandler.removeCallbacks(mUpdateRunnable);
                            loadTasks();
                            mHandler.postDelayed(mUpdateRunnable, REFRESH_DELAY_MS);
                        });
                    });
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void showToast(String message) {
        if (isAdded() && getContext() != null) {
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        mHandler.post(mUpdateRunnable);
    }

    @Override
    public void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mUpdateRunnable);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandler.removeCallbacks(mUpdateRunnable);
        binding = null;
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
