package com.freerunner.kernelmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.SelectableItem;
import java.util.List;

public class SelectionAdapter extends RecyclerView.Adapter<SelectionAdapter.ViewHolder> {

    private final List<? extends SelectableItem<?>> items;

    public SelectionAdapter(List<? extends SelectableItem<?>> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile_selection, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SelectableItem<?> item = items.get(position);

        holder.checkBox.setOnCheckedChangeListener(null);

        holder.checkBox.setText(item.getTitle());
        holder.checkBox.setChecked(item.isSelected());
        holder.description.setText(item.getDescription());

        holder.checkBox.setOnCheckedChangeListener((v, isChecked) -> item.setSelected(isChecked));
        holder.itemView.setOnClickListener(v -> holder.checkBox.toggle());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        CheckBox checkBox;
        TextView description;

        ViewHolder(View itemView) {
            super(itemView);
            checkBox = itemView.findViewById(android.R.id.text1);
            description = itemView.findViewById(android.R.id.text2);
        }
    }
}
