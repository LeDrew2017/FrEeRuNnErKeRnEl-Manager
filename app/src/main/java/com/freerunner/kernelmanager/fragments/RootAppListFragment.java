package com.freerunner.kernelmanager.fragments;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.RootAppAdapter;
import com.freerunner.kernelmanager.models.AppItem;
import com.freerunner.kernelmanager.utils.KsuProfileManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RootAppListFragment extends Fragment implements RootAppAdapter.OnAppClickListener {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private RootAppAdapter adapter;
    private ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_root_app_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        executor = Executors.newSingleThreadExecutor();

        recyclerView = view.findViewById(R.id.recycler_root_apps);
        progressBar = view.findViewById(R.id.progress_root_loading);

        adapter = new RootAppAdapter(this);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadApps();
    }

    private void loadApps() {
        progressBar.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);

        executor.submit(() -> {
            if (getContext() == null) return;

            PackageManager pm = getContext().getPackageManager();
            Set<String> rootedPackages = KsuProfileManager.getRootedPackages(pm);
            List<ApplicationInfo> installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
            List<AppItem> appItems = new ArrayList<>();
            for (ApplicationInfo info : installedApps) {
                if ((info.flags & ApplicationInfo.FLAG_SYSTEM) == 0 || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                    boolean isRooted = rootedPackages.contains(info.packageName);
                    appItems.add(new AppItem(
                            info.loadLabel(pm).toString(),
                            info.packageName,
                            info.loadIcon(pm),
                            isRooted
                    ));
                }
            }

            Collections.sort(appItems, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

            mainHandler.post(() -> {
                if (isAdded()) {
                    adapter.setApps(appItems);
                    progressBar.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    @Override
    public void onItemClick(AppItem app) {
        AppProfileFragment fragment = new AppProfileFragment();
        Bundle args = new Bundle();
        args.putString("package_name", app.getPackageName());
        args.putString("app_name", app.getName());
        fragment.setArguments(args);

        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment)
                    .addToBackStack(null)
                    .commit();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) executor.shutdown();
    }
}
