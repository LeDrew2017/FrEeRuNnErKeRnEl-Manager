package com.freerunner.kernelmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.databinding.ItemRootAppBinding;
import com.freerunner.kernelmanager.models.AppItem;
import java.util.ArrayList;
import java.util.List;

public class RootAppAdapter extends RecyclerView.Adapter<RootAppAdapter.ViewHolder> {

    private List<AppItem> apps = new ArrayList<>();
    private final OnAppClickListener listener;

    public interface OnAppClickListener {
        void onItemClick(AppItem app);
        void onRootToggled(AppItem app, boolean isChecked);
    }

    public RootAppAdapter(OnAppClickListener listener) {
        this.listener = listener;
    }

    public void setApps(List<AppItem> newApps) {
        this.apps = newApps;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRootAppBinding binding = ItemRootAppBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(apps.get(position));
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemRootAppBinding binding;

        ViewHolder(ItemRootAppBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(AppItem app) {
            binding.appName.setText(app.getName());
            binding.packageName.setText(app.getPackageName());
            binding.appIcon.setImageDrawable(app.getIcon());

            binding.rootSwitch.setOnCheckedChangeListener(null);
            binding.rootSwitch.setChecked(app.isRootGranted());

            binding.labelRoot.setVisibility(app.isRootGranted() ? View.VISIBLE : View.GONE);
            binding.labelUmount.setVisibility(!app.isRootGranted() && app.isUnmount() ? View.VISIBLE : View.GONE);
            binding.labelCustom.setVisibility(app.hasCustomProfile() ? View.VISIBLE : View.GONE);
            binding.labelDefault.setVisibility(!app.isRootGranted() && !app.isUnmount() && !app.hasCustomProfile() ? View.VISIBLE : View.GONE);

            binding.getRoot().setOnClickListener(v -> listener.onItemClick(app));

            binding.rootSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                app.setRootGranted(isChecked);
                listener.onRootToggled(app, isChecked);
            });
        }
    }
}
