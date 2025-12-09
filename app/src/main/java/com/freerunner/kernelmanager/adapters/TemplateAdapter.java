package com.freerunner.kernelmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.RootTemplate;
import java.util.ArrayList;
import java.util.List;

public class TemplateAdapter extends RecyclerView.Adapter<TemplateAdapter.ViewHolder> {

    private final List<RootTemplate> templates = new ArrayList<>();
    private final OnTemplateActionListener listener;

    public interface OnTemplateActionListener {
        void onEdit(RootTemplate template);
        void onDelete(RootTemplate template);
    }

    public TemplateAdapter(OnTemplateActionListener listener) {
        this.listener = listener;
    }

    public void setTemplates(List<RootTemplate> list) {
        templates.clear();
        if (list != null) {
            templates.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        RootTemplate template = templates.get(position);
        holder.name.setText(template.getName());

        if (holder.btnApply != null) {
            holder.btnApply.setVisibility(View.GONE);
        }

        holder.btnEdit.setOnClickListener(v -> listener.onEdit(template));
        boolean isProtected = "Full Root".equals(template.getName());

        if (holder.btnDelete != null) {
            holder.btnDelete.setOnClickListener(v -> listener.onDelete(template));
            holder.btnDelete.setEnabled(!isProtected);
            holder.btnDelete.setAlpha(isProtected ? 0.5f : 1.0f);
        }
    }

    @Override
    public int getItemCount() {
        return templates.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView name;
        ImageButton btnEdit, btnDelete, btnApply;

        ViewHolder(View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.text_profile_name);
            btnEdit = itemView.findViewById(R.id.button_profile_edit);
            btnDelete = itemView.findViewById(R.id.button_profile_delete);
            btnApply = itemView.findViewById(R.id.button_profile_apply);
        }
    }
}
