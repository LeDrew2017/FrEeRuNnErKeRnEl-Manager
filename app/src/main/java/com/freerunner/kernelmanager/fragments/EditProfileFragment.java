package com.freerunner.kernelmanager.fragments;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.SelectionAdapter;
import com.freerunner.kernelmanager.models.ProfileCapabilities;
import com.freerunner.kernelmanager.models.ProfileGroups;
import com.freerunner.kernelmanager.models.SelectableItem;
import com.freerunner.kernelmanager.utils.KsuProfileManager;
import com.google.android.material.appbar.MaterialToolbar;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EditProfileFragment extends Fragment {

    private String packageName;
    private EditText inputUid, inputGid, inputContext, inputRules;
    private RadioGroup radioNamespace;
    private RecyclerView recyclerGroups, recyclerCaps;

    private List<SelectableItem<ProfileGroups>> groupItems;
    private List<SelectableItem<ProfileCapabilities>> capItems;

    private ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_edit_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        executor = Executors.newSingleThreadExecutor();

        if (getArguments() != null) {
            packageName = getArguments().getString("package_name");
        }

        MaterialToolbar toolbar = view.findViewById(R.id.toolbar_edit_profile);
        toolbar.setNavigationOnClickListener(v -> {
            if (getActivity() != null) requireActivity().getSupportFragmentManager().popBackStack();
        });

        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_save_profile) {
                saveProfile();
                return true;
            }
            return false;
        });

        inputUid = view.findViewById(R.id.input_uid);
        inputGid = view.findViewById(R.id.input_gid);
        inputContext = view.findViewById(R.id.input_selinux_context);
        inputRules = view.findViewById(R.id.input_selinux_rules);
        radioNamespace = view.findViewById(R.id.radio_group_namespace);

        recyclerGroups = view.findViewById(R.id.recycler_groups);
        recyclerCaps = view.findViewById(R.id.recycler_capabilities);

        initSelectionLists();
        loadCurrentProfile();
    }

    private void initSelectionLists() {
        groupItems = new ArrayList<>();
        for (ProfileGroups group : ProfileGroups.values()) {
            groupItems.add(new SelectableItem<>(group, group.getDisplay(), group.getDesc()));
        }

        capItems = new ArrayList<>();
        for (ProfileCapabilities cap : ProfileCapabilities.values()) {
            capItems.add(new SelectableItem<>(cap, cap.getDisplay(), cap.getDesc()));
        }

        recyclerGroups.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerCaps.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerGroups.setAdapter(new SelectionAdapter(groupItems));
        recyclerCaps.setAdapter(new SelectionAdapter(capItems));
    }

    private void loadCurrentProfile() {
        executor.submit(() -> {
            Context context = getContext();
            if (context == null || !isAdded()) return;
            JSONObject profile = KsuProfileManager.getProfile(context, packageName);

            mainHandler.post(() -> {
                if (!isAdded() || getContext() == null) return;

                if (profile != null) {
                    inputUid.setText(String.valueOf(profile.optInt("uid", 0)));
                    inputGid.setText(String.valueOf(profile.optInt("gid", 0)));
                    inputContext.setText(profile.optString("context", "u:r:su:s0"));
                    inputRules.setText(profile.optString("rules", ""));

                    int ns = profile.optInt("namespace", KsuProfileManager.NAMESPACE_INHERITED);
                    if (radioNamespace != null) {
                        if (ns == KsuProfileManager.NAMESPACE_GLOBAL) radioNamespace.check(R.id.radio_ns_global);
                        else if (ns == KsuProfileManager.NAMESPACE_INDIVIDUAL) radioNamespace.check(R.id.radio_ns_individual);
                        else radioNamespace.check(R.id.radio_ns_inherited);
                    }

                    JSONArray groupsJson = profile.optJSONArray("groups");
                    if (groupsJson != null) {
                        for (int i = 0; i < groupsJson.length(); i++) {
                            int gid = groupsJson.optInt(i);
                            for (SelectableItem<ProfileGroups> item : groupItems) {
                                if (item.getItem().getGid() == gid) item.setSelected(true);
                            }
                        }
                    } else if (profile.optBoolean("rootUseDefault", true)) {
                        groupItems.get(0).setSelected(true);
                    }

                    JSONArray capsJson = profile.optJSONArray("capabilities");
                    if (capsJson != null) {
                        for (int i = 0; i < capsJson.length(); i++) {
                            int capId = capsJson.optInt(i);
                            for (SelectableItem<ProfileCapabilities> item : capItems) {
                                if (item.getItem().getCap() == capId) item.setSelected(true);
                            }
                        }
                    }

                    recyclerGroups.getAdapter().notifyDataSetChanged();
                    recyclerCaps.getAdapter().notifyDataSetChanged();
                } else {
                    inputUid.setText("0");
                    inputGid.setText("0");
                    inputContext.setText("u:r:su:s0");
                    inputRules.setText("");
                    groupItems.get(0).setSelected(true);
                    if (radioNamespace != null) radioNamespace.check(R.id.radio_ns_inherited);

                    recyclerGroups.getAdapter().notifyDataSetChanged();
                    recyclerCaps.getAdapter().notifyDataSetChanged();
                }
            });
        });
    }

    private void saveProfile() {
        String uidStr = inputUid.getText().toString().trim();
        String gidStr = inputGid.getText().toString().trim();
        String contextStr = inputContext.getText().toString().trim();
        String rulesStr = inputRules.getText().toString().trim();

        if (uidStr.isEmpty()) uidStr = "0";
        if (gidStr.isEmpty()) gidStr = "0";

        int tempNamespace = KsuProfileManager.NAMESPACE_INHERITED;
        if (radioNamespace != null) {
            int id = radioNamespace.getCheckedRadioButtonId();
            if (id == R.id.radio_ns_global) tempNamespace = KsuProfileManager.NAMESPACE_GLOBAL;
            else if (id == R.id.radio_ns_individual) tempNamespace = KsuProfileManager.NAMESPACE_INDIVIDUAL;
        }

        final int finalNamespace = tempNamespace;

        try {
            int targetUid = Integer.parseInt(uidStr);
            int targetGid = Integer.parseInt(gidStr);

            List<ProfileGroups> selectedGroups = new ArrayList<>();
            for (SelectableItem<ProfileGroups> item : groupItems) {
                if (item.isSelected()) selectedGroups.add(item.getItem());
            }

            List<ProfileCapabilities> selectedCaps = new ArrayList<>();
            for (SelectableItem<ProfileCapabilities> item : capItems) {
                if (item.isSelected()) selectedCaps.add(item.getItem());
            }

            executor.submit(() -> {
                Context context = getContext();
                if (context == null || !isAdded()) return;

                int realUid = -1;
                try {
                    realUid = context.getPackageManager().getApplicationInfo(packageName, 0).uid;
                } catch (PackageManager.NameNotFoundException e) {
                    e.printStackTrace();
                }

                if (realUid != -1) {
                    KsuProfileManager.grantCustomRoot(
                            packageName,
                            targetUid,
                            targetGid,
                            selectedGroups,
                            selectedCaps,
                            realUid,
                            rulesStr,
                            contextStr,
                            finalNamespace,
                            ""
                    );

                    mainHandler.post(() -> {
                        if (isAdded() && getActivity() != null) {
                            Toast.makeText(getContext(), R.string.toast_profile_applied, Toast.LENGTH_SHORT).show();
                            requireActivity().getSupportFragmentManager().popBackStack();
                        }
                    });
                }
            });

        } catch (NumberFormatException e) {
            Toast.makeText(getContext(), "Invalid UID or GID format", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) executor.shutdown();
    }
}
