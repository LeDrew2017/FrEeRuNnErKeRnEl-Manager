package com.freerunner.kernelmanager.adapters;

import android.content.Context;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R; // Added import
import com.freerunner.kernelmanager.databinding.ItemBackupFileBinding;
import com.freerunner.kernelmanager.models.BackupFile;
import java.util.List;
import java.util.Locale;

public class BackupAdapter extends RecyclerView.Adapter<BackupAdapter.BackupViewHolder> {

    private final List<BackupFile> mBackupFiles;
    private final OnBackupInteractionListener mListener;
    private final Context mContext;

    public interface OnBackupInteractionListener {
        void onRestore(BackupFile backupFile);
        void onShare(BackupFile backupFile);
        void onDelete(BackupFile backupFile);
    }

    public BackupAdapter(Context context, List<BackupFile> backupFiles, OnBackupInteractionListener listener) {
        this.mContext = context;
        this.mBackupFiles = backupFiles;
        this.mListener = listener;
    }

    @NonNull
    @Override
    public BackupViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        ItemBackupFileBinding binding = ItemBackupFileBinding.inflate(inflater, parent, false);
        return new BackupViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull BackupViewHolder holder, int position) {
        BackupFile backupFile = mBackupFiles.get(position);
        holder.bind(mContext, backupFile, mListener);
    }

    @Override
    public int getItemCount() {
        return mBackupFiles.size();
    }

    static class BackupViewHolder extends RecyclerView.ViewHolder {
        private final ItemBackupFileBinding binding;

        public BackupViewHolder(ItemBackupFileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Context context, BackupFile backupFile, OnBackupInteractionListener listener) {
            binding.textBackupName.setText(backupFile.getName());

            String typeStr = "Unknown";
            switch (backupFile.getType()) {
                case CONFIG:
                    typeStr = "Complete Config";
                    binding.buttonBackupRestore.setText(R.string.backup_restore_button); // Use Import text variation maybe?
                    break;
                case BOOT_IMAGE:
                    typeStr = "Boot Image";
                    binding.buttonBackupRestore.setText(R.string.backup_restore_button);
                    break;
            }

            String sizeStr = Formatter.formatShortFileSize(context, backupFile.getSize());
            binding.textBackupDetails.setText(context.getString(R.string.backup_details_format, typeStr, sizeStr));

            binding.buttonBackupRestore.setOnClickListener(v -> listener.onRestore(backupFile));
            binding.buttonBackupShare.setOnClickListener(v -> listener.onShare(backupFile));
            binding.buttonBackupDelete.setOnClickListener(v -> listener.onDelete(backupFile));

            // Set Content Descriptions
            binding.buttonBackupRestore.setContentDescription(
                context.getString(R.string.cd_backup_restore_button, backupFile.getName())
            );
            binding.buttonBackupShare.setContentDescription(
                context.getString(R.string.cd_backup_share_button, backupFile.getName())
            );
            binding.buttonBackupDelete.setContentDescription(
                context.getString(R.string.cd_backup_delete_button, backupFile.getName())
            );
        }
    }
}
