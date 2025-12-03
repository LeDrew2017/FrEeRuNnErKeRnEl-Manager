package com.freerunner.kernelmanager.adapters;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.managers.ModuleManager.ModuleInfo;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class ModuleAdapter extends ListAdapter<ModuleInfo, ModuleAdapter.ModuleViewHolder> {

    private final OnModuleInteractionListener mListener;

    public interface OnModuleInteractionListener {
        void onToggle(ModuleInfo module, boolean isEnabled);
        void onUninstall(ModuleInfo module);
        void onOpenWebUI(ModuleInfo module);
    }

    public ModuleAdapter(OnModuleInteractionListener listener) {
        super(new DiffCallback());
        this.mListener = listener;
    }

    @NonNull
    @Override
    public ModuleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_module, parent, false);
        return new ModuleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ModuleViewHolder holder, int position) {
        holder.bind(getItem(position), mListener);
    }

    static class ModuleViewHolder extends RecyclerView.ViewHolder {
        private final TextView mName;
        private final TextView mVersion;
        private final TextView mDescription;
        private final TextView mStatus;
        private final SwitchMaterial mSwitch;
        private final ImageButton mBtnWeb;
        private final ImageButton mBtnDelete;

        ModuleViewHolder(@NonNull View itemView) {
            super(itemView);
            mName = itemView.findViewById(R.id.text_module_name);
            mVersion = itemView.findViewById(R.id.text_module_version);
            mDescription = itemView.findViewById(R.id.text_module_description);
            mSwitch = itemView.findViewById(R.id.switch_module_toggle);
            mBtnWeb = itemView.findViewById(R.id.btn_module_web);
            mBtnDelete = itemView.findViewById(R.id.btn_module_delete);

            mStatus = itemView.findViewById(R.id.text_module_author);
        }

        void bind(ModuleInfo module, OnModuleInteractionListener listener) {
            mName.setText(module.name);
            mVersion.setText(module.version);
            mDescription.setText(module.description);

            if (module.toBeRemoved) {
                mStatus.setText(module.author + " (Remove Pending)");
                mStatus.setTextColor(Color.RED);
                itemView.setAlpha(0.5f);
                mBtnDelete.setImageResource(android.R.drawable.ic_menu_revert);
            } else if (module.toBeUpdated) {
                mStatus.setText(module.author + " (Update Pending)");
                mStatus.setTextColor(Color.parseColor("#FF9800"));
                itemView.setAlpha(1.0f);
                mBtnDelete.setImageResource(android.R.drawable.ic_menu_delete);
            } else {
                mStatus.setText(module.author);
                mStatus.setTextColor(mName.getTextColors());
                itemView.setAlpha(module.enabled ? 1.0f : 0.6f);
                mBtnDelete.setImageResource(android.R.drawable.ic_menu_delete);
            }

            mSwitch.setOnCheckedChangeListener(null);
            mSwitch.setChecked(module.enabled);
            mSwitch.setOnCheckedChangeListener((v, isChecked) -> {
                if (v.isPressed()) listener.onToggle(module, isChecked);
            });

            if (module.webUiUrl != null) {
                mBtnWeb.setVisibility(View.VISIBLE);
                mBtnWeb.setOnClickListener(v -> listener.onOpenWebUI(module));
            } else {
                mBtnWeb.setVisibility(View.GONE);
            }

            mBtnDelete.setOnClickListener(v -> listener.onUninstall(module));
        }
    }

    private static class DiffCallback extends DiffUtil.ItemCallback<ModuleInfo> {
        @Override
        public boolean areItemsTheSame(@NonNull ModuleInfo oldItem, @NonNull ModuleInfo newItem) {
            return oldItem.id.equals(newItem.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull ModuleInfo oldItem, @NonNull ModuleInfo newItem) {
            return oldItem.enabled == newItem.enabled &&
                   oldItem.toBeRemoved == newItem.toBeRemoved &&
                   oldItem.toBeUpdated == newItem.toBeUpdated &&
                   oldItem.version.equals(newItem.version);
        }
    }
}
