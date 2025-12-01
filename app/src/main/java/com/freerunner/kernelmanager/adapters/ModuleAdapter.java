package com.freerunner.kernelmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.Module;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.List;

public class ModuleAdapter extends RecyclerView.Adapter<ModuleAdapter.ModuleViewHolder> {

    private final List<Module> mModuleList = new ArrayList<>();
    private final OnModuleInteractionListener mListener;

    public interface OnModuleInteractionListener {
        void onToggle(Module module, boolean isEnabled);
        void onUninstall(Module module);
        void onRunScript(Module module);
        void onOpenWebUI(Module module);
    }

    public ModuleAdapter(OnModuleInteractionListener listener) {
        this.mListener = listener;
    }

    public void updateList(List<Module> modules) {
        mModuleList.clear();
        mModuleList.addAll(modules);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ModuleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_module, parent, false);
        return new ModuleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ModuleViewHolder holder, int position) {
        Module module = mModuleList.get(position);
        holder.bind(module, mListener);
    }

    @Override
    public int getItemCount() {
        return mModuleList.size();
    }

    static class ModuleViewHolder extends RecyclerView.ViewHolder {
        private final TextView mName;
        private final TextView mVersion;
        private final TextView mDescription;
        private final SwitchMaterial mSwitch;
        private final ImageButton mBtnScript;
        private final ImageButton mBtnWeb;
        private final ImageButton mBtnDelete;

        ModuleViewHolder(@NonNull View itemView) {
            super(itemView);
            mName = itemView.findViewById(R.id.text_module_name);
            mVersion = itemView.findViewById(R.id.text_module_version);
            mDescription = itemView.findViewById(R.id.text_module_description);
            mSwitch = itemView.findViewById(R.id.switch_module_toggle);
            mBtnScript = itemView.findViewById(R.id.btn_module_script);
            mBtnWeb = itemView.findViewById(R.id.btn_module_web);
            mBtnDelete = itemView.findViewById(R.id.btn_module_delete);
        }

        void bind(Module module, OnModuleInteractionListener listener) {
            mName.setText(module.getName());
            mVersion.setText(module.getVersion());
            mDescription.setText(module.getDescription());
            mSwitch.setOnCheckedChangeListener(null);
            mSwitch.setChecked(module.isEnabled());
            mSwitch.setOnCheckedChangeListener((v, isChecked) -> {
                if (v.isPressed()) listener.onToggle(module, isChecked);
            });

            if (module.hasActionScript()) {
                mBtnScript.setVisibility(View.VISIBLE);
                mBtnScript.setOnClickListener(v -> listener.onRunScript(module));
            } else {
                mBtnScript.setVisibility(View.GONE);
            }

            if (module.hasWebUI()) {
                mBtnWeb.setVisibility(View.VISIBLE);
                mBtnWeb.setOnClickListener(v -> listener.onOpenWebUI(module));
            } else {
                mBtnWeb.setVisibility(View.GONE);
            }

            mBtnDelete.setOnClickListener(v -> listener.onUninstall(module));
        }
    }
}
