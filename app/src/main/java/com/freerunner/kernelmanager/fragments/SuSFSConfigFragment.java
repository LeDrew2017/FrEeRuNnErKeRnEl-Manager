package com.freerunner.kernelmanager.fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.utils.KsuSystem;
import com.freerunner.kernelmanager.utils.SuSFSManager;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import java.util.HashSet;
import java.util.Set;

public class SuSFSConfigFragment extends Fragment {

    private SuSFSManager manager;
    private SharedPreferences prefs;

    private SwitchMaterial switchAutoStart, switchLog, switchAvc, switchHideMounts, switchHideBl, switchCleanup, switchZygote;
    private TextInputEditText inputUname, inputBuildTime, inputAndroidData, inputSdcard;
    private TextView textPathList;
    private Button btnApplySpoof, btnApplyPaths, btnClearAll;
    private Button btnAddPath, btnAddLoop, btnAddMap, btnAddKstat, btnAddKstatConfig;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_susfs_config, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        manager = SuSFSManager.getInstance(requireContext());
        prefs = requireContext().getSharedPreferences("susfs_config", Context.MODE_PRIVATE);

        if (!KsuSystem.isSusfsSupported(requireContext())) {
            new AlertDialog.Builder(requireContext())
                .setTitle("Not Supported")
                .setMessage("SuSFS is not detected or supported on this kernel.")
                .setPositiveButton("Close", (d, w) -> {
                    if (getActivity() != null) getParentFragmentManager().popBackStack();
                })
                .setCancelable(false)
                .show();
            return;
        }

        initViews(view);
        loadState();
        setupListeners();
    }

    private void initViews(View view) {
        switchAutoStart = view.findViewById(R.id.switch_auto_start);
        switchLog = view.findViewById(R.id.switch_enable_log);
        switchAvc = view.findViewById(R.id.switch_avc_spoof);
        switchHideMounts = view.findViewById(R.id.switch_hide_mounts);
        switchHideBl = view.findViewById(R.id.switch_hide_bl);
        switchCleanup = view.findViewById(R.id.switch_cleanup);
        switchZygote = view.findViewById(R.id.switch_zygote);

        inputUname = view.findViewById(R.id.input_uname);
        inputBuildTime = view.findViewById(R.id.input_build_time);
        inputAndroidData = view.findViewById(R.id.input_android_data);
        inputSdcard = view.findViewById(R.id.input_sdcard);
        textPathList = view.findViewById(R.id.text_path_list);

        btnApplySpoof = view.findViewById(R.id.btn_apply_spoof);
        btnApplyPaths = view.findViewById(R.id.btn_apply_paths);
        btnClearAll = view.findViewById(R.id.btn_clear_all);

        btnAddPath = view.findViewById(R.id.btn_add_path);
        btnAddLoop = view.findViewById(R.id.btn_add_loop);
        btnAddMap = view.findViewById(R.id.btn_add_map);
        btnAddKstat = view.findViewById(R.id.btn_add_kstat);
        btnAddKstatConfig = view.findViewById(R.id.btn_add_kstat_config);
    }

    private void loadState() {
        switchAutoStart.setChecked(manager.isAutoStartEnabled());
        switchLog.setChecked(manager.isLogEnabled());
        switchAvc.setChecked(manager.isAvcSpoofingEnabled());
        switchHideMounts.setChecked(manager.isHideSusMountsEnabled());
        switchHideBl.setChecked(manager.isHideBLEnabled());
        switchCleanup.setChecked(manager.isCleanupResidueEnabled());
        switchZygote.setChecked(manager.isUmountZygoteEnabled());

        inputUname.setText(manager.getUname());
        inputBuildTime.setText(manager.getBuildTime());
        inputAndroidData.setText(manager.getAndroidDataPath());
        inputSdcard.setText(manager.getSdcardPath());

        updatePathListDisplay();
    }

    private void setupListeners() {
        switchAutoStart.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setAutoStartEnabled(c); });
        switchLog.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setEnableLog(c); });
        switchAvc.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setEnableAvcLogSpoofing(c); });
        switchHideMounts.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setHideSusMounts(c); });
        switchHideBl.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setEnableHideBL(c); });
        switchCleanup.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setCleanupResidue(c); });
        switchZygote.setOnCheckedChangeListener((v, c) -> { if (v.isPressed()) manager.setUmountZygote(c); });

        btnApplySpoof.setOnClickListener(v -> {
             manager.setUname(inputUname.getText().toString(), inputBuildTime.getText().toString());
             Toast.makeText(getContext(), "Spoofing Applied", Toast.LENGTH_SHORT).show();
        });

        btnApplyPaths.setOnClickListener(v -> {
             manager.setAndroidDataPath(inputAndroidData.getText().toString());
             manager.setSdcardPath(inputSdcard.getText().toString());
             Toast.makeText(getContext(), "Paths Applied", Toast.LENGTH_SHORT).show();
        });

        setupListButton(btnAddPath, "Hide Path", "Enter path to hide", manager::addSusPath);
        setupListButton(btnAddLoop, "Hide Loop", "Enter loop path to hide", manager::addSusLoopPath);
        setupListButton(btnAddMap, "Hide Map", "Enter memory map path", manager::addSusMap);
        setupListButton(btnAddKstat, "Spoof Kstat Path", "Enter path to spoof kstat", manager::addKstatPath);

        btnAddKstatConfig.setOnClickListener(v -> showKstatConfigDialog());

        btnClearAll.setOnClickListener(v -> {
            new AlertDialog.Builder(requireContext())
                .setTitle("Clear All?")
                .setMessage("This will remove ALL hidden paths, maps, and configs.")
                .setPositiveButton("Clear", (d, w) -> {
                    manager.clearSet("sus_paths");
                    manager.clearSet("sus_loop_paths");
                    manager.clearSet("sus_maps");
                    manager.clearSet("kstat_configs");
                    manager.clearSet("add_kstat_paths");
                    updatePathListDisplay();
                    Toast.makeText(getContext(), "All Lists Cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
        });

        if (textPathList != null) {
            textPathList.setOnLongClickListener(v -> {
                btnClearAll.performClick();
                return true;
            });
        }
    }

    private void setupListButton(Button btn, String title, String hint, Consumer<String> action) {
        btn.setOnClickListener(v -> {
            EditText input = new EditText(getContext());
            input.setHint(hint);
            new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setView(input)
                .setPositiveButton("Add", (d, w) -> {
                    String val = input.getText().toString().trim();
                    if (!val.isEmpty()) {
                        action.accept(val);
                        updatePathListDisplay();
                        Toast.makeText(getContext(), "Added: " + val, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }

    private void showKstatConfigDialog() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 40);

        EditText path = new EditText(getContext()); path.setHint("Path");
        EditText ino = new EditText(getContext()); ino.setHint("Ino (default)");
        EditText size = new EditText(getContext()); size.setHint("Size (default)");

        layout.addView(path);
        layout.addView(ino);
        layout.addView(size);

        new AlertDialog.Builder(requireContext())
            .setTitle("Add Static Kstat")
            .setView(layout)
            .setPositiveButton("Add", (d, w) -> {
                String p = path.getText().toString().trim();
                if (p.isEmpty()) return;
                String i = ino.getText().toString().trim();
                if (i.isEmpty()) i = "default";
                String s = size.getText().toString().trim();
                if (s.isEmpty()) s = "default";

                String config = p + "|" + i + "|default|default|" + s + "|default|default|default|default|default|default|default|default";
                manager.addKstatConfig(config);
                updatePathListDisplay();
                Toast.makeText(getContext(), "Kstat Config Added", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void updatePathListDisplay() {
        if (textPathList == null) return;

        Set<String> paths = manager.getSusPaths();
        if (paths.isEmpty()) {
            textPathList.setText("No custom hidden paths.");
            return;
        }

        StringBuilder sb = new StringBuilder();
        for (String path : paths) {
            sb.append("• ").append(path).append("\n");
        }
        textPathList.setText(sb.toString().trim());
    }

    interface Consumer<T> { void accept(T t); }
}
