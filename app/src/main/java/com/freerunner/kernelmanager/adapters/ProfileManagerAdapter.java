package com.freerunner.kernelmanager.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.models.SystemProfile;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;

public class ProfileManagerAdapter extends RecyclerView.Adapter<ProfileManagerAdapter.ProfileViewHolder> {

    private final List<SystemProfile> mProfileList = new ArrayList<>();
    private final OnProfileInteractionListener mListener;
    private String mActiveProfileName;

    public interface OnProfileInteractionListener {
        void onProfileClicked(SystemProfile profile);
        void onProfileEditClicked(SystemProfile profile);
        void onProfileDeleteClicked(SystemProfile profile);
        void onProfileApplyClicked(SystemProfile profile);
    }

    public ProfileManagerAdapter(Map<String, SystemProfile> profileMap, OnProfileInteractionListener listener) {
        this.mListener = listener;
        updateProfiles(profileMap);
    }

    public void updateProfiles(Map<String, SystemProfile> profileMap) {
        mProfileList.clear();
        mProfileList.addAll(profileMap.values());
        mProfileList.sort((p1, p2) -> p1.getName().compareToIgnoreCase(p2.getName()));
        notifyDataSetChanged();
    }

    public void setActiveProfile(String profileName) {
        this.mActiveProfileName = profileName;
    }

    @NonNull
    @Override
    public ProfileViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_profile, parent, false);
        return new ProfileViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProfileViewHolder holder, int position) {
        SystemProfile profile = mProfileList.get(position);
        holder.bind(profile, mListener, mActiveProfileName);
    }

    @Override
    public int getItemCount() {
        return mProfileList.size();
    }

    static class ProfileViewHolder extends RecyclerView.ViewHolder {
        private final TextView mProfileName;
        private final ImageButton mEditButton;
        private final ImageButton mDeleteButton;
        private final ImageButton mApplyButton;
        private final TextView mActiveIndicator;

        ProfileViewHolder(@NonNull View itemView) {
            super(itemView);
            mProfileName = itemView.findViewById(R.id.text_profile_name);
            mEditButton = itemView.findViewById(R.id.button_profile_edit);
            mDeleteButton = itemView.findViewById(R.id.button_profile_delete);
            mApplyButton = itemView.findViewById(R.id.button_profile_apply);
            mActiveIndicator = itemView.findViewById(R.id.text_profile_active_indicator);
        }

        void bind(SystemProfile profile, OnProfileInteractionListener listener, String activeProfileName) {
            mProfileName.setText(profile.getName());

            itemView.setOnClickListener(v -> listener.onProfileClicked(profile));
            mEditButton.setOnClickListener(v -> listener.onProfileEditClicked(profile));
            mDeleteButton.setOnClickListener(v -> listener.onProfileDeleteClicked(profile));
            mApplyButton.setOnClickListener(v -> listener.onProfileApplyClicked(profile));

            if (mActiveIndicator != null) {
                if (profile.getName().equals(activeProfileName)) {
                    mActiveIndicator.setVisibility(View.VISIBLE);
                } else {
                    mActiveIndicator.setVisibility(View.GONE);
                }
            }
        }
    }
}
