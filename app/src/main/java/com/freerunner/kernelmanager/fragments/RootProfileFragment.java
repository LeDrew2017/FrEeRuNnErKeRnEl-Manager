package com.freerunner.kernelmanager.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import com.freerunner.kernelmanager.databinding.FragmentRootProfileBinding;
import com.google.android.material.tabs.TabLayoutMediator;

public class RootProfileFragment extends Fragment {

    private FragmentRootProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentRootProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupViewPager();

        if (binding.toolbar != null) {
            binding.toolbar.setTitle("Superuser");
            binding.toolbar.setNavigationOnClickListener(v -> {
                if (getActivity() != null) getActivity().onBackPressed();
            });
        }
    }

    private void setupViewPager() {
        RootPagerAdapter adapter = new RootPagerAdapter(this);
        binding.viewPager.setAdapter(adapter);

        new TabLayoutMediator(binding.tabLayout, binding.viewPager, (tab, position) -> {
            switch (position) {
                case 0:
                    tab.setText("Apps");
                    break;
                case 1:
                    tab.setText("Templates");
                    break;
                case 2:
                    tab.setText("Settings");
            }
        }).attach();
    }

    private static class RootPagerAdapter extends FragmentStateAdapter {
        public RootPagerAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case 0:
                    return new RootAppListFragment();
                case 1:
                    return new TemplateListFragment();
                default:
                    // Optional: A settings fragment for global root configs (logging, safe mode)
                    // Reusing generic settings or a dedicated sub-fragment
                    return new RootSettingsFragment();
            }
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }

    // Placeholder if you haven't created RootSettingsFragment yet,
    // to prevent compilation error if you switch itemCount to 3
    public static class RootSettingsFragment extends Fragment {
        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
            return new View(getContext());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
