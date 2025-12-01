package com.freerunner.kernelmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.AppItem;
import java.util.ArrayList;
import java.util.List;

public class RootAppAdapter extends RecyclerView.Adapter<RootAppAdapter.ViewHolder> {

    private final List<AppItem> apps = new ArrayList<>();
    private final OnAppClickListener listener;

    public interface OnAppClickListener {
        void onItemClick(AppItem app);
    }

    public RootAppAdapter(OnAppClickListener listener) {
        this.listener = listener;
    }

    public void setApps(List<AppItem> newApps) {
        apps.clear();
        apps.addAll(newApps);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_root_app, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppItem app = apps.get(position);
        holder.icon.setImageDrawable(app.getIcon());
        holder.name.setText(app.getName());
        holder.pkg.setText(app.getPackageName());
        
        if (app.isRootGranted()) {
            holder.statusIcon.setVisibility(View.VISIBLE);
        } else {
            holder.statusIcon.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(app));
    }

    @Override
    public int getItemCount() { return apps.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView name, pkg;
        ImageView statusIcon;

        ViewHolder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.img_app_icon);
            name = itemView.findViewById(R.id.text_app_name);
            pkg = itemView.findViewById(R.id.text_app_pkg);
            statusIcon = itemView.findViewById(R.id.img_root_status);
        }
    }
}
