package com.freerunner.kernelmanager.fragments;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.RootAppAdapter;
import com.freerunner.kernelmanager.managers.RootAccessManager;
import com.freerunner.kernelmanager.models.AppItem;
import com.freerunner.kernelmanager.viewmodels.RootViewModel;

public class RootAppListFragment extends Fragment implements RootAppAdapter.OnAppClickListener {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private RootAppAdapter adapter;
    private RootViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_root_app_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerView = view.findViewById(R.id.recycler_root_apps);
        progressBar = view.findViewById(R.id.progress_root_loading);

        adapter = new RootAppAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(RootViewModel.class);

        viewModel.appList.observe(getViewLifecycleOwner(), apps -> {
            adapter.setApps(apps);
        });

        viewModel.isLoading.observe(getViewLifecycleOwner(), isLoading -> {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            recyclerView.setVisibility(isLoading ? View.GONE : View.VISIBLE);
        });

        viewModel.loadApps();
    }

    @Override
    public void onItemClick(AppItem app) {
        AppProfileFragment fragment = new AppProfileFragment();
        Bundle args = new Bundle();
        args.putString("package_name", app.getPackageName());
        args.putString("app_name", app.getName());
        try {
            int uid = requireContext().getPackageManager().getPackageInfo(app.getPackageName(), 0).applicationInfo.uid;
            args.putInt("uid", uid);
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            return;
        }

        fragment.setArguments(args);

        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment)
                    .addToBackStack(null)
                    .commit();
        }
    }

    public void onRootToggled(AppItem app, boolean isChecked) {
         try {
            int uid = requireContext().getPackageManager().getPackageInfo(app.getPackageName(), 0).applicationInfo.uid;
            boolean success = RootAccessManager.getInstance().toggleRoot(app.getPackageName(), uid, isChecked);
            if (!success) {
                Toast.makeText(getContext(), "Failed to update root status", Toast.LENGTH_SHORT).show();
                // Revert UI if necessary
            }
        } catch (Exception e) {
            Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
