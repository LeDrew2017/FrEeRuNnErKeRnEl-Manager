package com.freerunner.kernelmanager.fragments;

import android.app.AppOpsManager;
import android.app.DownloadManager;
import android.app.ProgressDialog;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.method.ScrollingMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;
import android.net.ConnectivityManager;
import java.net.InetAddress;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.freerunner.kernelmanager.BuildConfig;
import com.freerunner.kernelmanager.R;
import com.freerunner.kernelmanager.adapters.BackupAdapter;
import com.freerunner.kernelmanager.databinding.DialogRebootOptionsBinding;
import com.freerunner.kernelmanager.databinding.FragmentSettingsBinding;
import com.freerunner.kernelmanager.models.AppConfig;
import com.freerunner.kernelmanager.models.BackupFile;
import com.freerunner.kernelmanager.models.GithubAsset;
import com.freerunner.kernelmanager.models.GithubRelease;
import com.freerunner.kernelmanager.models.SystemProfile;
import com.freerunner.kernelmanager.models.profile.CpuSettings;
import com.freerunner.kernelmanager.models.profile.GpuSettings;
import com.freerunner.kernelmanager.models.profile.IoSchedulerSettings;
import com.freerunner.kernelmanager.models.profile.MemorySettings;
import com.freerunner.kernelmanager.models.profile.PolicySettings;
import com.freerunner.kernelmanager.models.profile.VoltageSettings;
import com.freerunner.kernelmanager.services.BatteryMonitorService;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.PreferencesManager;
import com.freerunner.kernelmanager.utils.RootUtils;
import com.freerunner.kernelmanager.utils.SysfsReader;
import com.freerunner.kernelmanager.utils.KsuSystem;
import com.freerunner.kernelmanager.utils.SuSFSManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SettingsFragment extends Fragment implements BackupAdapter.OnBackupInteractionListener {

    private FragmentSettingsBinding binding;
    private RootUtils mRootUtils;
    private SysfsReader mSysfs;
    private LogManager mLogManager;
    private PreferencesManager mPrefsManager;
    private Gson mGson;
    private ContentResolver mContentResolver;
    private ExecutorService mExecutor;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private ProgressDialog mProgressDialog;

    private BackupAdapter mBackupAdapter;
    private final List<BackupFile> mBackupList = new ArrayList<>();
    private int[] mScrollPosition = null;

    private static final String BOOT_PARTITION = "/dev/block/by-name/boot";
    private static final String RECOVERY_PARTITION = "/dev/block/by-name/recovery";
    private static final String BACKUP_DIR = "KernelManager/backups";
    private static final int WRITE_VERIFY_DELAY_MS = 100;

    private static final String DEFAULT_CPU_GOV = "schedutil";
    private static final int DEFAULT_CPU0_MAX = 1950000;
    private static final int DEFAULT_CPU0_MIN = 442000;
    private static final int DEFAULT_CPU4_MAX = 2314000;
    private static final int DEFAULT_CPU4_MIN = 507000;
    private static final int DEFAULT_CPU6_MAX = 2530000;
    private static final int DEFAULT_CPU6_MIN = 356000;
    private static final String DEFAULT_GPU_GOV = "interactive";
    private static final int DEFAULT_SWAPPINESS = 160;
    private static final String DEFAULT_TCP_CONG = "bic";
    private static final int DEFAULT_DIRTY_RATIO = 20;
    private static final int DEFAULT_DIRTY_BG_RATIO = 5;
    private static final int DEFAULT_VFS_CACHE = 20;
    private static final String DEFAULT_IO_SCHED = "cfq";
    private static final int DEFAULT_READ_AHEAD = 128;
    private static final int DEFAULT_NR_REQUESTS = 256;
    private static final int DEFAULT_VOLTAGE_MARGIN = 0;

    private static final String GITHUB_API_URL = "https://api.github.com/repos/LeDrew2017/FreeRunnerKernel/releases";

    private static final Pattern KERNEL_VERSION_PATTERN = Pattern.compile("(v\\d+\\.\\d+)");
    private String mDeviceCodename = "";
    private String mCurrentKernelVersion = "";
    private GithubRelease mLatestRelease;
    private GithubAsset mSelectedAsset;
    private DownloadManager mDownloadManager;
    private long mDownloadID = -1L;
    private Uri mDownloadedFileUri = null;
    private final Handler mDownloadProgressHandler = new Handler(Looper.getMainLooper());

    private String findBlockDevice() {
        String[] blockDevices = {
            "/sys/block/sda",
            "/sys/block/sdb",
            "/sys/block/mmcblk0",
            "/sys/block/mmcblk1"
        };
        for (String device : blockDevices) {
            if (mSysfs.sysfsExists(device + "/queue/scheduler")) {
                return device;
            }
        }
        return null;
    }

    private final ActivityResultLauncher<String[]> mOpenFileLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onFileSelectedToImport);

    private final ActivityResultLauncher<String[]> mOpenZipLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onZipFileSelectedToFlash);

    private final ActivityResultLauncher<String[]> mOpenImgLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onImgFileSelectedToFlash);

    private final ActivityResultLauncher<String[]> mOpenRecoveryImgLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onRecoveryImgFileSelectedToFlash);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentSettingsBinding.bind(view);
        mRootUtils = RootUtils.getInstance();
        mSysfs = SysfsReader.getInstance();
        mLogManager = LogManager.getInstance();
        mPrefsManager = PreferencesManager.getInstance(requireContext());
        mGson = new Gson();
        mContentResolver = requireActivity().getContentResolver();
        mDownloadManager = (DownloadManager) requireActivity().getSystemService(Context.DOWNLOAD_SERVICE);

        if (mExecutor == null || mExecutor.isShutdown() || mExecutor.isTerminated()) {
            mExecutor = Executors.newSingleThreadExecutor();
        }

        if (getContext() != null) {
            mProgressDialog = new ProgressDialog(getContext());
            mProgressDialog.setCancelable(false);
            requireActivity().registerReceiver(mDownloadReceiver, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_NOT_EXPORTED);
        }

        setupRecyclerViews();
        loadDeviceInfo();
        loadSwitchStates();
        loadBackupFiles();
        setupListeners();

        binding.textUpdaterLatestVersion.setText("Tap to check");

        if (mScrollPosition != null && binding.settingsScrollView != null) {
            mHandler.post(() -> binding.settingsScrollView.scrollTo(mScrollPosition[0], mScrollPosition[1]));
        }
    }

    private void setupRecyclerViews() {
        mBackupAdapter = new BackupAdapter(getContext(), mBackupList, this);
        binding.recyclerViewBackups.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.recyclerViewBackups.setAdapter(mBackupAdapter);
    }

    private void loadBackupFiles() {
        mExecutor.submit(() -> {
            File backupDir = getBackupDir();
            File[] files = backupDir.listFiles();
            List<BackupFile> backups = new ArrayList<>();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && (file.getName().endsWith(".json") || file.getName().endsWith(".img"))) {
                        backups.add(new BackupFile(file));
                    }
                }
                Collections.sort(backups, (f1, f2) -> Long.compare(f2.getFile().lastModified(), f1.getFile().lastModified()));
            }

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;
                mBackupList.clear();
                mBackupList.addAll(backups);
                if (mBackupAdapter != null) {
                    mBackupAdapter.notifyDataSetChanged();
                } else {
                    setupRecyclerViews();
                }
            });
        });
    }

    private void loadDeviceInfo() {
        mDeviceCodename = Build.DEVICE;
        binding.textInfoModel.setText(getString(R.string.cpu_model_format, Build.MODEL));
        binding.textInfoCodename.setText("Codename: " + mDeviceCodename);
        binding.textInfoAndroid.setText("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        binding.textInfoSoc.setText("SoC: " + Build.HARDWARE);

        Context context = getContext();
        mExecutor.submit(() -> {
            String kernel = mSysfs.readSysfs("/proc/version");
            String ram = mSysfs.readSysfs("/proc/meminfo").lines().findFirst().orElse("");

            boolean isGki = com.freerunner.kernelmanager.utils.KsuSystem.isGki();
            String kernelType = isGki ? "GKI" : "Legacy/LKM";

            boolean isSusfsSupported = false;
            String susfsInfo = "";

            if (context != null) {
                isSusfsSupported = com.freerunner.kernelmanager.utils.KsuSystem.isSusfsSupported(context);
                if (isSusfsSupported) {
                     String ver = com.freerunner.kernelmanager.utils.KsuSystem.getSusfsVersion(context);
                     String variant = com.freerunner.kernelmanager.utils.KsuSystem.getSusfsVariant(context);
                     susfsInfo = "\nSuSFS: v" + ver + " (" + variant + ")";
                }
            }

            String susfsStatusText;
            if (!isSusfsSupported) {
                susfsStatusText = "Status: Unsupported / Not Detected";
            } else {
                SuSFSManager manager = SuSFSManager.getInstance(context);
                boolean autoStart = manager.isAutoStartEnabled();
                int hiddenPaths = manager.getSusPaths().size();
                if (autoStart) {
                    susfsStatusText = "Status: Auto-Start ON | Hidden: " + hiddenPaths;
                } else {
                    susfsStatusText = "Status: Manual Mode | Hidden: " + hiddenPaths;
                }
            }

            final String finalKernelType = kernelType;
            final String finalSusfsInfo = susfsInfo;
            final String finalSusfsStatusText = susfsStatusText;
            final boolean finalIsSusfsSupported = isSusfsSupported;

            mHandler.post(() -> {
                if (!isAdded() || binding == null) return;
                extractAndDisplayKernelVersion(kernel);
                String currentText = binding.textInfoKernel.getText().toString();
                binding.textInfoKernel.setText(currentText + "\nType: " + finalKernelType + finalSusfsInfo);

                TextView statusView = binding.getRoot().findViewById(R.id.text_susfs_status);
                if (statusView != null) {
                    statusView.setText(finalSusfsStatusText);
                }

                Button btnSusfs = binding.getRoot().findViewById(R.id.button_susfs_config);
                if (btnSusfs != null) {
                    btnSusfs.setEnabled(finalIsSusfsSupported);
                    btnSusfs.setAlpha(finalIsSusfsSupported ? 1.0f : 0.5f);
                }

                String ramText = getString(R.string.na);
                String[] ramParts = ram.split(":");
                if (ramParts.length > 1) {
                    String ramKbString = ramParts[1].trim().split(" ")[0];
                    try {
                        long ramKb = Long.parseLong(ramKbString);
                        double ramGb = ramKb / (1024.0 * 1024.0);
                        ramText = String.format(Locale.US, "%.2f GB", ramGb);
                    } catch (NumberFormatException e) {
                        ramText = ramParts[1].trim();
                    }
                }
                binding.textInfoRam.setText("RAM: " + ramText);
            });
        });
    }

    private void extractAndDisplayKernelVersion(String fullKernelString) {
        if (fullKernelString == null || fullKernelString.isEmpty()) return;

        Matcher matcher = KERNEL_VERSION_PATTERN.matcher(fullKernelString);
        if (matcher.find()) {
            mCurrentKernelVersion = matcher.group(1);
        } else {
            mCurrentKernelVersion = "N/A";
        }

        if (binding != null) {
            binding.textUpdaterCurrentVersion.setText(mCurrentKernelVersion);
            binding.textInfoKernel.setText("Kernel: " + fullKernelString.substring(0, Math.min(fullKernelString.length(), 60)) + "...");
        }
    }

    private void loadSwitchStates() {
    mExecutor.submit(() -> {
        boolean loggingEnabled = mPrefsManager.isLoggingEnabled();
        mHandler.post(() -> {
            if (!isAdded() || binding == null) return;
            binding.switchEnableLogging.setChecked(loggingEnabled);
            binding.switchApplyOnBoot.setChecked(mPrefsManager.isApplyOnBootEnabled());
        });
    });
}


    private void setupListeners() {
        binding.buttonBackupBoot.setOnClickListener(v -> backupBoot());
        binding.buttonSuperuserManagement.setOnClickListener(v -> navigateToRootProfileFragment());
        binding.buttonRestoreBoot.setOnClickListener(v -> selectBootImageToRestore());
        binding.buttonFlashZip.setOnClickListener(v -> mOpenZipLauncher.launch(new String[]{"application/zip", "*/*"}));
        binding.buttonFlashImg.setOnClickListener(v -> mOpenImgLauncher.launch(new String[]{"*/*"}));
        binding.buttonBackupRecovery.setOnClickListener(v -> backupRecovery());
        binding.buttonRestoreRecovery.setOnClickListener(v -> selectRecoveryImageToRestore());
        binding.buttonFlashRecoveryImg.setOnClickListener(v -> mOpenRecoveryImgLauncher.launch(new String[]{"*/*"}));
        binding.buttonExportConfig.setOnClickListener(v -> exportFullConfig());
        binding.buttonImportConfig.setOnClickListener(v -> mOpenFileLauncher.launch(new String[]{"application/json", "text/plain"}));
        binding.buttonRestoreDefaults.setOnClickListener(v -> confirmRestoreDefaults());
        binding.buttonRestoreDefaults.setOnLongClickListener(v -> {
            performUninstall();
            return true;
        });
        binding.buttonRebootOptions.setOnClickListener(v -> showRebootDialog());
        binding.buttonViewThermal.setOnClickListener(v -> navigateToThermalFragment());
        binding.buttonTaskManager.setOnClickListener(v -> navigateToTaskManagerFragment());
        binding.buttonViewBatteryStats.setOnClickListener(v -> toggleBatteryService());
        binding.buttonManageModules.setOnClickListener(v -> navigateToModuleList());
        binding.buttonBackupModules.setOnClickListener(v -> backupRootModules());
        binding.switchEnableLogging.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!buttonView.isPressed()) return;
            mPrefsManager.setLoggingEnabled(isChecked);

            if (isChecked) {
                showToast("Logging enabled (app restart required)");
            } else {
                showToast("Logging disabled (app restart required)");
            }
        });

        binding.switchApplyOnBoot.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!buttonView.isPressed()) return;
            mPrefsManager.setApplyOnBoot(isChecked);
            if (isChecked) {
                saveCurrentSettingsAsBootProfile();
                showToast(getString(R.string.toast_boot_settings_saved));
            } else {
                showToast("Apply on boot disabled");
            }
        });

        if (binding.buttonViewLogs != null) {
            binding.buttonViewLogs.setOnClickListener(v -> navigateToLogViewerFragment());
        }

        binding.buttonCheckForUpdate.setOnClickListener(v -> {
        if (!isAdded() || binding == null) return;
        checkForUpdates();
     });
        binding.buttonDownloadUpdate.setOnClickListener(v -> {
        if (!isAdded() || binding == null) return;
        startUpdateDownload();
     });
        binding.buttonInstallUpdate.setOnClickListener(v -> {
        if (!isAdded() || binding == null) return;
        if (mDownloadedFileUri != null) {
        onZipFileSelectedToFlash(mDownloadedFileUri);
    } else {
        showToast("Error: Downloaded file not found.");
    }
    });
        binding.textUpdaterChangelogBody.setMovementMethod(new ScrollingMovementMethod());

        Button btnSusfs = binding.getRoot().findViewById(R.id.button_susfs_config);
        if (btnSusfs != null) {
            btnSusfs.setOnClickListener(v -> navigateToSusfsConfig());
        }
    }

    private void navigateToSusfsConfig() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new SuSFSConfigFragment())
                    .addToBackStack(null)
                    .commit();
        }
    }

    private void navigateToProfileManager() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new ProfileManagerFragment())
                    .addToBackStack(null)
                    .commit();
        }
    }

    private void navigateToModuleList() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new ModuleListFragment())
                    .addToBackStack(null)
                    .commit();
        }
    }

    private void toggleBatteryService() {
        if (getActivity() != null) {
            Intent serviceIntent = new Intent(getActivity(), BatteryMonitorService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getActivity().startForegroundService(serviceIntent);
            } else {
                getActivity().startService(serviceIntent);
            }
            showToast("Battery notification started");
        }
    }

    private void checkForUpdates() {
    if (!isNetworkAvailable()) {
        showToast("No internet connection. Please check your network settings.");
        return;
    }

    showProgress("Checking for updates...");
    mExecutor.submit(() -> {
        try {
            GithubRelease release = fetchLatestRelease();
            mHandler.post(() -> onUpdateCheckSuccess(release));
        } catch (java.net.UnknownHostException e) {
            mHandler.post(() -> {
                hideProgress();
                showToast("Cannot reach GitHub servers. Check your DNS/internet.");
            });
        } catch (java.net.SocketTimeoutException e) {
            mHandler.post(() -> {
                hideProgress();
                showToast("Connection timeout. Try again later.");
            });
        } catch (Exception e) {
            mHandler.post(() -> {
                hideProgress();
                showToast("Update check failed: " + e.getMessage());
            });
        }
    });
}

    private GithubRelease fetchLatestRelease() throws IOException {
        URL url = new URL(GITHUB_API_URL);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept", "application/vnd.github.v3+json");
        connection.connect();

        int responseCode = connection.getResponseCode();
        if (responseCode == HttpURLConnection.HTTP_OK) {
            InputStreamReader inputStreamReader = new InputStreamReader(connection.getInputStream());
            try (BufferedReader reader = new BufferedReader(inputStreamReader)) {
                JsonElement element = JsonParser.parseReader(reader);

                if (element.isJsonArray()) {
                    GithubRelease[] releases = mGson.fromJson(element, GithubRelease[].class);
                    if (releases != null && releases.length > 0) {
                        return releases[0];
                    }
                } else if (element.isJsonObject()) {
                    return mGson.fromJson(element, GithubRelease.class);
                }

                throw new IOException("No releases found or invalid JSON format");
            }
        } else {
            throw new IOException("HTTP error " + responseCode);
        }
    }

    private void onUpdateCheckSuccess(GithubRelease release) {
        hideProgress();
        if (release == null || release.getTagName() == null) {
            showToast("Failed to get release information.");
            return;
        }

        mLatestRelease = release;
        binding.textUpdaterLatestVersion.setText(release.getTagName());

        if (!isVersionNewer(mCurrentKernelVersion, release.getTagName())) {
            showToast("You are running the latest version!");
            binding.layoutUpdateAvailable.setVisibility(View.GONE);
            binding.layoutDownloading.setVisibility(View.GONE);
        } else {
            findAssetsForDevice(release);
        }
    }

    private boolean isVersionNewer(String currentVersion, String serverVersion) {
        if (currentVersion == null || serverVersion == null) return false;
        try {
            String v1Str = currentVersion.toLowerCase().replace("v", "").trim();
            String v2Str = serverVersion.toLowerCase().replace("v", "").trim();
            if (v1Str.isEmpty() || v1Str.equals("n/a")) return true;
            if (v2Str.isEmpty()) return false;
            double v1 = Double.parseDouble(v1Str);
            double v2 = Double.parseDouble(v2Str);
            return v2 > v1;
        } catch (Exception e) {
            return false;
        }
    }

    private void findAssetsForDevice(GithubRelease release) {
        if (release.getAssets() == null || release.getAssets().isEmpty()) {
            showToast("Update " + release.getTagName() + " found, but no download files are attached.");
            return;
        }

        List<GithubAsset> matchingAssets = new ArrayList<>();
        String targetFilenamePart = "-" + mDeviceCodename + "-";
        for (GithubAsset asset : release.getAssets()) {
            if (asset.getName() != null && asset.getName().toLowerCase().contains(targetFilenamePart.toLowerCase()) && asset.getName().endsWith(".zip")) {
                matchingAssets.add(asset);
            }
        }

        if (matchingAssets.isEmpty()) {
            showToast("Update " + release.getTagName() + " found, but no file for your device (" + mDeviceCodename + ") was found.");
            binding.layoutUpdateAvailable.setVisibility(View.GONE);
            binding.layoutDownloading.setVisibility(View.GONE);
        } else if (matchingAssets.size() == 1) {
            showUpdateAvailableUI(matchingAssets.get(0));
        } else {
            showAssetSelectionDialog(matchingAssets);
        }
    }

    private void showAssetSelectionDialog(List<GithubAsset> assets) {
        if (getContext() == null) return;
        CharSequence[] assetNames = new CharSequence[assets.size()];
        for (int i = 0; i < assets.size(); i++) {
            assetNames[i] = assets.get(i).getName();
        }

        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle("Multiple files found for " + mDeviceCodename)
                .setItems(assetNames, (dialog, which) -> {
                    showUpdateAvailableUI(assets.get(which));
                })
                .setNegativeButton(R.string.dialog_cancel, (dialog, which) -> {
                     binding.layoutUpdateAvailable.setVisibility(View.GONE);
                     binding.layoutDownloading.setVisibility(View.GONE);
                })
                .show();
    }

    private void showUpdateAvailableUI(GithubAsset asset) {
        mSelectedAsset = asset;
        binding.textUpdaterChangelogTitle.setText("Update " + mLatestRelease.getTagName() + " Available!");
        binding.textUpdaterChangelogBody.setText(mLatestRelease.getBody() != null ? mLatestRelease.getBody() : "No changelog provided.");
        binding.layoutUpdateAvailable.setVisibility(View.VISIBLE);
        binding.layoutDownloading.setVisibility(View.GONE);
    }

    private void startUpdateDownload() {
        if (mSelectedAsset == null) {
            showToast("Error: No update file selected.");
            return;
        }

        binding.layoutUpdateAvailable.setVisibility(View.GONE);
        binding.layoutDownloading.setVisibility(View.VISIBLE);
        binding.buttonInstallUpdate.setVisibility(View.GONE);
        binding.progressBarDownload.setProgress(0);
        binding.textDownloadStatus.setText("Starting download...");

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(mSelectedAsset.getDownloadUrl()));
        request.setTitle("Downloading Kernel: " + mSelectedAsset.getName());
        request.setDescription(mLatestRelease.getTagName());
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, mSelectedAsset.getName());

        try {
            mDownloadID = mDownloadManager.enqueue(request);
            mDownloadProgressHandler.post(mDownloadProgressChecker);
        } catch (Exception e) {
             showToast("Download failed to start: " + e.getMessage());
             binding.layoutDownloading.setVisibility(View.GONE);
             binding.layoutUpdateAvailable.setVisibility(View.VISIBLE);
        }
    }

    private boolean isNetworkAvailable() {
    ConnectivityManager cm = (ConnectivityManager) requireContext()
            .getSystemService(Context.CONNECTIVITY_SERVICE);
         if (cm == null) return false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        android.net.Network network = cm.getActiveNetwork();
        if (network == null) return false;
        android.net.NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
        return capabilities != null && (
                capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET));
        } else {
        android.net.NetworkInfo networkInfo = cm.getActiveNetworkInfo();
        return networkInfo != null && networkInfo.isConnected();
        }
    }

    private boolean canResolveHost(String hostname) {
        try {
        InetAddress.getByName(hostname);
        return true;
        } catch (Exception e) {
        return false;
       }
   }

    private final Runnable mDownloadProgressChecker = new Runnable() {
        @Override
        public void run() {
            if (mDownloadID == -1L || !isAdded() || binding == null) return;
            DownloadManager.Query query = new DownloadManager.Query();
            query.setFilterById(mDownloadID);

            Cursor cursor = null;
            try {
                cursor = mDownloadManager.query(query);
                if (cursor != null && cursor.moveToFirst()) {
                    int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int bytesDownloadedColumn = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                    int bytesTotalColumn = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);

                    if (statusColumn == -1 || bytesDownloadedColumn == -1 || bytesTotalColumn == -1) {

                         mDownloadProgressHandler.removeCallbacks(this);
                         return;
                    }

                    int status = cursor.getInt(statusColumn);
                    long bytesDownloaded = cursor.getLong(bytesDownloadedColumn);
                    long bytesTotal = cursor.getLong(bytesTotalColumn);

                    if (bytesTotal <= 0) {
                        binding.progressBarDownload.setIndeterminate(true);
                        binding.textDownloadStatus.setText("Downloading... (Initializing)");
                    } else {
                        binding.progressBarDownload.setIndeterminate(false);
                        int progress = (int) ((bytesDownloaded * 100) / bytesTotal);
                        binding.progressBarDownload.setProgress(progress);
                        binding.textDownloadStatus.setText(String.format(Locale.US, "Downloading... (%s / %s)",
                                formatFileSize(bytesDownloaded), formatFileSize(bytesTotal)));
                    }

                    if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED || status == DownloadManager.STATUS_PENDING) {
                        mDownloadProgressHandler.postDelayed(this, 500);
                    }
                }
            } catch (Exception e) {

                mDownloadProgressHandler.removeCallbacks(this);
            } finally {
                if (cursor != null) {
                    cursor.close();
                }
            }
        }
    };

    private final BroadcastReceiver mDownloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!isAdded() || binding == null) return;
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (mDownloadID != id) return;

            mDownloadProgressHandler.removeCallbacks(mDownloadProgressChecker);
            DownloadManager.Query query = new DownloadManager.Query();
            query.setFilterById(mDownloadID);

            Cursor cursor = null;
            try {
                 cursor = mDownloadManager.query(query);
                if (cursor != null && cursor.moveToFirst()) {
                     int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                     if (statusColumn == -1) {
                          showToast("Download status unknown.");
                          if (binding != null) {
                              binding.layoutDownloading.setVisibility(View.GONE);
                              binding.layoutUpdateAvailable.setVisibility(View.VISIBLE);
                          }
                          return;
                     }

                    int status = cursor.getInt(statusColumn);
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        mDownloadedFileUri = mDownloadManager.getUriForDownloadedFile(mDownloadID);
                        if (binding != null) {
                            binding.textDownloadStatus.setText("Download complete. Ready to install.");
                            binding.progressBarDownload.setIndeterminate(false);
                            binding.progressBarDownload.setProgress(100);
                            binding.buttonInstallUpdate.setVisibility(View.VISIBLE);
                        }
                    } else {
                        showToast("Download failed. Please try again.");
                        if (binding != null) {
                            binding.layoutDownloading.setVisibility(View.GONE);
                            binding.layoutUpdateAvailable.setVisibility(View.VISIBLE);
                        }
                    }
                }
            } catch (Exception e) {

                 showToast("Error processing download completion.");
                 if (binding != null) {
                     binding.layoutDownloading.setVisibility(View.GONE);
                 }
            } finally {
                 if (cursor != null) {
                     cursor.close();
                 }
                mDownloadID = -1L;
                mSelectedAsset = null;
            }
        }
    };

    private String formatFileSize(long size) {
        if (size < 0) return "0 B";
        if (size < 1024) return size + " B";
        int z = (63 - Long.numberOfLeadingZeros(size)) / 10;
        return String.format(Locale.US, "%.1f %sB", (double) size / (1L << (z * 10)), " KMGTPE".charAt(z));
    }

    private void confirmRestoreDefaults() {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
            .setTitle(R.string.restore_defaults_q)
            .setMessage(R.string.restore_defaults_message)
            .setPositiveButton(R.string.dialog_continue, (dialog, which) -> restoreDefaultSettingsInternal())
            .setNegativeButton(R.string.dialog_cancel, null)
            .show();
    }

    private void restoreDefaultSettingsInternal() {
    showProgress(getString(R.string.toast_restoring_defaults));
    mExecutor.submit(() -> {
        PolicySettings p0Default = new PolicySettings(DEFAULT_CPU_GOV, DEFAULT_CPU0_MAX, DEFAULT_CPU0_MIN);
        PolicySettings p4Default = new PolicySettings(DEFAULT_CPU_GOV, DEFAULT_CPU4_MAX, DEFAULT_CPU4_MIN);
        PolicySettings p6Default = new PolicySettings(DEFAULT_CPU_GOV, DEFAULT_CPU6_MAX, DEFAULT_CPU6_MIN);

        VoltageSettings voltageDefaults = new VoltageSettings(
                DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN,
                DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN,
                DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN,
                DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN,
                DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN, DEFAULT_VOLTAGE_MARGIN,
                DEFAULT_VOLTAGE_MARGIN
        );

        CpuSettings cpuDefaults = new CpuSettings(p0Default, p4Default, p6Default, null, voltageDefaults);
        GpuSettings gpuDefaults = new GpuSettings(DEFAULT_GPU_GOV, 0, 0);
        IoSchedulerSettings ioDefaults = new IoSchedulerSettings(DEFAULT_IO_SCHED, DEFAULT_READ_AHEAD);
        MemorySettings memDefaults = new MemorySettings(DEFAULT_SWAPPINESS, DEFAULT_TCP_CONG, ioDefaults, DEFAULT_DIRTY_RATIO, DEFAULT_DIRTY_BG_RATIO, DEFAULT_VFS_CACHE);

        SystemProfile defaultProfile = new SystemProfile.Builder()
                .setName("Defaults")
                .setCpuSettings(cpuDefaults)
                .setGpuSettings(gpuDefaults)
                .setMemorySettings(memDefaults)
                .build();

        boolean success = com.freerunner.kernelmanager.utils.ProfileApplier.applyProfile(defaultProfile, getContext());

        String blockDevice = findBlockDevice();
        if (blockDevice != null) {
            success &= writeAndVerify_Normal(blockDevice + "/queue/nr_requests", String.valueOf(DEFAULT_NR_REQUESTS));
        }
        success &= writeAndVerify_Normal(MemoryFragment.VM_DIRTY_RATIO, String.valueOf(DEFAULT_DIRTY_RATIO));
        success &= writeAndVerify_Normal(MemoryFragment.VM_DIRTY_BG_RATIO, String.valueOf(DEFAULT_DIRTY_BG_RATIO));
        success &= writeAndVerify_Normal(MemoryFragment.VM_VFS_CACHE_PRESSURE, String.valueOf(DEFAULT_VFS_CACHE));

        hideProgress();
        final boolean finalSuccess = success;
        mHandler.post(() -> {
            if (finalSuccess) {
                showToast(getString(R.string.toast_defaults_restored));
            } else {
                showToast(getString(R.string.toast_defaults_restore_failed));
            }
        });
    });
}


    private void navigateToThermalFragment() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new ThermalFragment())
                    .addToBackStack(null)
                    .commit();
        }
    }

    private void navigateToTaskManagerFragment() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new TaskManagerFragment())
                    .addToBackStack(null)
                    .commit();
        }
    }

    private void navigateToLogViewerFragment() {
    if (getActivity() != null) {
        getActivity().getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new LogViewerFragment())
                .addToBackStack(null)
                .commit();
    }
}

    private void saveCurrentSettingsAsBootProfile() {
        mExecutor.submit(() -> {
            SystemProfile currentProfile = captureCurrentSettings("BootProfile");
            mPrefsManager.saveCurrentSettingsAsBootProfile(currentProfile);
        });
    }

    private void selectBootImageToRestore() {
        if (mBackupList.isEmpty()) { showToast(getString(R.string.toast_no_backups)); return; }
        List<BackupFile> imgBackups = new ArrayList<>();
        for (BackupFile bf : mBackupList) {
            if (bf.getType() == BackupFile.BackupType.BOOT_IMAGE) imgBackups.add(bf);
        }
        if (imgBackups.isEmpty()) { showToast(getString(R.string.toast_no_boot_backups)); return; }
        CharSequence[] items = new CharSequence[imgBackups.size()];
        for(int i=0; i<imgBackups.size(); i++) items[i] = imgBackups.get(i).getName();
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_select_boot_restore)
                .setItems(items, (dialog, which) -> confirmRestoreBootImage(imgBackups.get(which).getFile()))
                .show();
    }

    private void selectRecoveryImageToRestore() {
    File backupDir = getBackupDir();
    File[] files = backupDir.listFiles((dir, name) -> name.startsWith("recovery_backup_") && name.endsWith(".img"));
    List<File> recoveryBackups = new ArrayList<>();
    if (files != null) {
        recoveryBackups.addAll(Arrays.asList(files));
        recoveryBackups.sort((f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));
    }
    if (recoveryBackups.isEmpty()) { showToast(getString(R.string.toast_no_recovery_backups)); return; }
    CharSequence[] items = new CharSequence[recoveryBackups.size()];
    for(int i = 0; i < recoveryBackups.size(); i++) items[i] = recoveryBackups.get(i).getName();
    if (getContext() == null) return;
    new AlertDialog.Builder(getContext())
            .setTitle(R.string.toast_select_recovery_restore)
            .setItems(items, (dialog, which) -> confirmRestoreRecoveryImage(recoveryBackups.get(which)))
            .show();
}

    private void confirmRestoreBootImage(File imageFile) {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_restore_boot_q)
                .setMessage(getString(R.string.toast_restore_boot_message, imageFile.getName()))
                .setPositiveButton(R.string.toast_restore_boot_button, (d, w) -> restoreBootImageInternal(imageFile))
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void confirmRestoreRecoveryImage(File imageFile) {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_restore_recovery_q)
                .setMessage(getString(R.string.toast_restore_recovery_message, imageFile.getName()))
                .setPositiveButton(R.string.toast_restore_recovery_button, (d, w) -> restoreRecoveryImageInternal(imageFile))
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void backupBoot() {
        showProgress(getString(R.string.toast_backing_up));
        mExecutor.submit(() -> {
            File backupDir = getBackupDir();
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String outPath = new File(backupDir, "boot_backup_" + timestamp + ".img").getAbsolutePath();
            String command = "dd if=" + BOOT_PARTITION + " of=" + outPath + " bs=4096";
            mRootUtils.executeCommand(command);
            hideProgress();
            showToast(getString(R.string.toast_backup_created, outPath));
            loadBackupFiles();
        });
    }

    private void backupRecovery() {
        showProgress(getString(R.string.toast_backing_up_recovery));
        mExecutor.submit(() -> {
            File backupDir = getBackupDir();
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String outPath = new File(backupDir, "recovery_backup_" + timestamp + ".img").getAbsolutePath();
            String command = "dd if=" + RECOVERY_PARTITION + " of=" + outPath + " bs=4096";
            mRootUtils.executeCommand(command);
            hideProgress();
            showToast(getString(R.string.toast_backup_recovery_created, outPath));
            loadBackupFiles();
        });
    }

    private void onFileSelectedToImport(Uri uri) {
        if (uri == null) return;
        File tempFile = new File(requireActivity().getCacheDir(), "import_config.json");
        try (InputStream in = mContentResolver.openInputStream(uri);
             FileOutputStream out = new FileOutputStream(tempFile)) {
            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) > 0) out.write(buffer, 0, len);
            confirmImportConfig(tempFile);
        } catch (IOException | SecurityException e) {
            showToast(getString(R.string.error_failed_read));
        }
    }

    private void onZipFileSelectedToFlash(Uri uri) {
        if (uri == null) return;
        if (getContext() == null) return;

        boolean isKsuSupported = com.freerunner.kernelmanager.utils.KsuSystem.isSusfsSupported(getContext())
                || mRootUtils.fileExists("/data/adb/ksu/bin/ksud");

        AlertDialog.Builder builder = new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_flash_zip_q)
                .setMessage("Choose installation method:");

        if (isKsuSupported) {
            builder.setPositiveButton("Direct Install (KSU)", (d, w) -> performDirectInstall(uri));
            builder.setNeutralButton("Inject KPM (Recovery)", (d, w) -> flashZipWithKpm(uri));
            builder.setNegativeButton("Standard Flash (Recovery)", (d, w) -> flashZipStandard(uri));
        } else {
            builder.setMessage(R.string.toast_flash_zip_message);
            builder.setPositiveButton(R.string.toast_flash_zip_button, (d, w) -> flashZipStandard(uri));
            builder.setNegativeButton(R.string.dialog_cancel, null);
        }

        builder.show();
    }

    private void flashZipStandard(Uri uri) {
        showProgress(getString(R.string.toast_preparing_zip));
        mExecutor.submit(() -> {
            String zipPath = copyUriToCache(uri, "zip");
            if (zipPath == null) { hideProgress(); return; }
            String recoveryCommand = "--update_package=/cache/kernel_flash.zip";
            String tempCommandPath = new File(requireActivity().getCacheDir(), "command").getAbsolutePath();
            String cacheZipPath = "/cache/kernel_flash.zip";
            mRootUtils.writeToFile(tempCommandPath, recoveryCommand);
            mRootUtils.executeCommand("cp " + zipPath + " " + cacheZipPath);
            mRootUtils.executeCommand("cp " + tempCommandPath + " /cache/recovery/command");
            new File(zipPath).delete();
            new File(tempCommandPath).delete();
            hideProgress();
            showToast(getString(R.string.toast_rebooting_recovery));
            mRootUtils.executeCommand("reboot recovery");
        });
    }

    private void flashZipWithKpm(Uri uri) {
        showProgress("Downloading tools & Injecting KPM...");
        mExecutor.submit(() -> {
            Context context = requireContext();
            com.freerunner.kernelmanager.utils.RemoteToolsDownloader downloader =
                new com.freerunner.kernelmanager.utils.RemoteToolsDownloader(context);
            if (!downloader.prepareTools()) {
                hideProgress();
                showToast("Failed to download KPM tools.");
                return;
            }

            String toolsDir = downloader.getToolsDir();
            String zipPath = copyUriToCache(uri, "zip");
            if (zipPath == null) { hideProgress(); return; }

            String workDir = context.getCacheDir() + "/kpm_work";
            mRootUtils.executeCommand("rm -rf " + workDir);
            mRootUtils.executeCommand("mkdir -p " + workDir);
            mRootUtils.executeCommand("unzip -o \"" + zipPath + "\" -d " + workDir);

            String findImgCmd = "find " + workDir + " -name 'Image' -o -name 'Image.gz' -o -name 'kernel' | head -n 1";
            String imagePath = mRootUtils.executeCommand(findImgCmd).trim();

            if (imagePath.isEmpty()) {
                hideProgress();
                showToast("Kernel Image not found in zip.");
                return;
            }

            String patchCmd = String.format(Locale.US,
                "cd %s && %s/kptools -p -s 123 -i \"%s\" -k %s/kpimg -o \"%s\"",
                new File(imagePath).getParent(), toolsDir, imagePath, toolsDir, imagePath
            );

            String patchResult = mRootUtils.executeCommand(patchCmd);
            String newZipPath = context.getCacheDir() + "/kpm_patched.zip";
            String zipCmd = "cd " + workDir + " && zip -r \"" + newZipPath + "\" .";
            mRootUtils.executeCommand(zipCmd);

            if (new File(newZipPath).exists()) {
                new File(zipPath).delete();
                String recoveryCommand = "--update_package=/cache/kernel_flash.zip";
                String tempCommandPath = new File(requireActivity().getCacheDir(), "command").getAbsolutePath();
                mRootUtils.writeToFile(tempCommandPath, recoveryCommand);
                mRootUtils.executeCommand("cp " + newZipPath + " /cache/kernel_flash.zip");
                mRootUtils.executeCommand("cp " + tempCommandPath + " /cache/recovery/command");

                mRootUtils.executeCommand("rm -rf " + workDir);
                new File(newZipPath).delete();

                hideProgress();
                showToast(getString(R.string.toast_rebooting_recovery));
                mRootUtils.executeCommand("reboot recovery");
            } else {
                hideProgress();
                showToast("Failed to repack patched kernel.");
            }
        });
    }

    private void onImgFileSelectedToFlash(Uri uri) {
        if (uri == null) return;
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_flash_img_q)
                .setMessage(R.string.toast_flash_img_message)
                .setPositiveButton(R.string.toast_flash_img_button, (d, w) -> flashImage(uri))
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void flashImage(Uri uri) {
        showProgress(getString(R.string.toast_flashing_img));
        mExecutor.submit(() -> {
            String imgPath = copyUriToCache(uri, "img");
            if (imgPath == null) { hideProgress(); return; }
            String command = "dd if=" + imgPath + " of=" + BOOT_PARTITION + " bs=4096";
            mRootUtils.executeCommand(command);
            mRootUtils.executeCommand("sync");
            new File(imgPath).delete();
            hideProgress();
            showToast(getString(R.string.toast_flash_complete));
            mRootUtils.executeCommand("reboot");
        });
    }

    private void onRecoveryImgFileSelectedToFlash(Uri uri) {
        if (uri == null) return;
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_flash_recovery_img_q)
                .setMessage(R.string.toast_flash_recovery_img_message)
                .setPositiveButton(R.string.toast_flash_recovery_img_button, (d, w) -> flashRecoveryImage(uri))
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void flashRecoveryImage(Uri uri) {
        showProgress(getString(R.string.toast_flashing_recovery_img));
        mExecutor.submit(() -> {
            String imgPath = copyUriToCache(uri, "img");
            if (imgPath == null) { hideProgress(); return; }
            String command = "dd if=" + imgPath + " of=" + RECOVERY_PARTITION + " bs=4096";
            mRootUtils.executeCommand(command);
            mRootUtils.executeCommand("sync");
            new File(imgPath).delete();
            hideProgress();
            showToast(getString(R.string.toast_flash_complete));
            mRootUtils.executeCommand("reboot");
        });
    }


    private void exportFullConfig() {
        showProgress(getString(R.string.toast_exporting_config));
        mExecutor.submit(() -> {
            AppConfig config = new AppConfig();
            config.setExportVersion(BuildConfig.VERSION_NAME);
            config.setExportDate(DateFormat.getDateTimeInstance().format(new Date()));
            AppConfig.DeviceInfo deviceInfo = new AppConfig.DeviceInfo();
            deviceInfo.model = Build.MODEL;
            deviceInfo.codename = Build.DEVICE;
            deviceInfo.androidVersion = Build.VERSION.RELEASE;
            deviceInfo.kernelVersion = mSysfs.readSysfs("/proc/version");
            config.setDeviceInfo(deviceInfo);
            AppConfig.AppSettings appSettings = new AppConfig.AppSettings();
            appSettings.applyOnBoot = mPrefsManager.isApplyOnBootEnabled();
            String selinuxPath = "/sys/fs/selinux/enforce";
            appSettings.selinuxMode = mSysfs.sysfsExists(selinuxPath) && mSysfs.readSysfs(selinuxPath).equals("1") ? "enforcing" : "permissive";
            config.setAppSettings(appSettings);
            config.setCpuSettings(captureCurrentCpuSettings());
            config.setGpuSettings(captureCurrentGpuSettings());
            config.setMemorySettings(captureCurrentMemorySettings());
            File backupDir = getBackupDir();
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String outPath = new File(backupDir, "full_config_" + timestamp + ".json").getAbsolutePath();
            try (FileWriter writer = new FileWriter(outPath)) {
                mGson.toJson(config, writer);
                hideProgress();
                showToast(getString(R.string.toast_config_exported, outPath));
                loadBackupFiles();
            } catch (Exception e) {
                hideProgress();
                showToast(getString(R.string.toast_export_failed, e.getMessage()));
            }
        });
    }

    private void showRebootDialog() {
        if (getContext() == null) return;
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        DialogRebootOptionsBinding rebootBinding = DialogRebootOptionsBinding.inflate(getLayoutInflater());
        dialog.setContentView(rebootBinding.getRoot());
        rebootBinding.textRebootSystem.setOnClickListener(v -> confirmReboot(getString(R.string.reboot_system), "reboot", dialog));
        rebootBinding.textRebootRecovery.setOnClickListener(v -> confirmReboot(getString(R.string.reboot_recovery), "reboot recovery", dialog));
        rebootBinding.textRebootDownload.setOnClickListener(v -> confirmReboot(getString(R.string.reboot_download), "reboot download", dialog));
        rebootBinding.textRebootSoft.setOnClickListener(v -> confirmReboot(getString(R.string.soft_reboot), "setprop ctl.restart zygote", dialog));
        rebootBinding.textPowerOff.setOnClickListener(v -> confirmReboot(getString(R.string.power_off), "reboot -p", dialog));
        dialog.show();
    }

    private void confirmReboot(String title, String command, BottomSheetDialog sheet) {
        sheet.dismiss();
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(title + "?")
                .setMessage(R.string.toast_reboot_message)
                .setPositiveButton(R.string.dialog_reboot, (d, w) -> {
                    showToast(getString(R.string.toast_rebooting));
                    mExecutor.submit(() -> mRootUtils.executeCommand(command));
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private File getBackupDir() {
        File dir = new File(Environment.getExternalStorageDirectory(), BACKUP_DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private String copyUriToCache(Uri uri, String extension) {
        String fileName = "temp_flash_" + System.currentTimeMillis() + "." + extension;
        if (getActivity() == null) return null;
        File tempFile = new File(getActivity().getCacheDir(), fileName);
        try (InputStream in = mContentResolver.openInputStream(uri);
             FileOutputStream out = new FileOutputStream(tempFile)) {
            byte[] buffer = new byte[4096];
            int len;
            while ((len = in.read(buffer)) > 0) out.write(buffer, 0, len);
            return tempFile.getAbsolutePath();
        } catch (IOException | SecurityException | NullPointerException e) {
            showToast(getString(R.string.error_failed_read));
            return null;
        }
    }

    private void showProgress(String message) {
        mHandler.post(() -> {
            if (!isAdded() || getActivity() == null) return;
            if (mProgressDialog == null && getContext() != null) {
                mProgressDialog = new ProgressDialog(getContext());
                mProgressDialog.setCancelable(false);
            }
            if (mProgressDialog != null && !mProgressDialog.isShowing()) {
                mProgressDialog.setMessage(message);
                mProgressDialog.show();
            }
        });
    }

    private void hideProgress() {
        mHandler.post(() -> {
            if (!isAdded() || getActivity() == null) return;
            if (mProgressDialog != null && mProgressDialog.isShowing()) {
                mProgressDialog.dismiss();
            }
        });
    }

    private void showToast(String message) {
        mHandler.post(() -> {
            if (isAdded() && getContext() != null) {
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private SystemProfile captureCurrentSettings(String profileName) {
        SystemProfile.Builder builder = new SystemProfile.Builder();
        builder.setName(profileName);
        builder.setType(SystemProfile.ProfileType.CUSTOM);
        builder.setCpuSettings(captureCurrentCpuSettings());
        builder.setGpuSettings(captureCurrentGpuSettings());
        builder.setMemorySettings(captureCurrentMemorySettings());
        return builder.build();
    }

    private CpuSettings captureCurrentCpuSettings() {
        PolicySettings p0 = new PolicySettings( mSysfs.readSysfs(CpuFragment.POLICY0_PATH + "/scaling_governor").trim(), mSysfs.readSysfsInt(CpuFragment.POLICY0_PATH + "/scaling_max_freq", 0), mSysfs.readSysfsInt(CpuFragment.POLICY0_PATH + "/scaling_min_freq", 0));
        PolicySettings p4 = new PolicySettings( mSysfs.readSysfs(CpuFragment.POLICY4_PATH + "/scaling_governor").trim(), mSysfs.readSysfsInt(CpuFragment.POLICY4_PATH + "/scaling_max_freq", 0), mSysfs.readSysfsInt(CpuFragment.POLICY4_PATH + "/scaling_min_freq", 0));
        PolicySettings p6 = new PolicySettings( mSysfs.readSysfs(CpuFragment.POLICY6_PATH + "/scaling_governor").trim(), mSysfs.readSysfsInt(CpuFragment.POLICY6_PATH + "/scaling_max_freq", 0), mSysfs.readSysfsInt(CpuFragment.POLICY6_PATH + "/scaling_min_freq", 0));
        VoltageSettings voltages = captureCurrentVoltageSettings();
        return new CpuSettings(p0, p4, p6, null, voltages);
    }

    private VoltageSettings captureCurrentVoltageSettings() {
        int lit = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[0], DEFAULT_VOLTAGE_MARGIN);
        int mid = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[1], DEFAULT_VOLTAGE_MARGIN);
        int big = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[2], DEFAULT_VOLTAGE_MARGIN);
        int g3d = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[3], DEFAULT_VOLTAGE_MARGIN);
        int mif = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[4], DEFAULT_VOLTAGE_MARGIN);
        int mfc = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[5], DEFAULT_VOLTAGE_MARGIN);
        int npu = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[6], DEFAULT_VOLTAGE_MARGIN);
        int aud = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[7], DEFAULT_VOLTAGE_MARGIN);
        int cam = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[8], DEFAULT_VOLTAGE_MARGIN);
        int cp = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[9], DEFAULT_VOLTAGE_MARGIN);
        int disp = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[10], DEFAULT_VOLTAGE_MARGIN);
        int fsys0 = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[11], DEFAULT_VOLTAGE_MARGIN);
        int intr = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[12], DEFAULT_VOLTAGE_MARGIN);
        int intcam = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[13], DEFAULT_VOLTAGE_MARGIN);
        int iva = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[14], DEFAULT_VOLTAGE_MARGIN);
        int score = mSysfs.readSysfsInt(CpuFragment.VOLTAGE_PATHS[15], DEFAULT_VOLTAGE_MARGIN);
        return new VoltageSettings(lit, mid, big, g3d, mif, mfc, npu, aud, cam, cp, disp, fsys0, intr, intcam, iva, score);
    }

    private GpuSettings captureCurrentGpuSettings() {
        String pathPrefix = determineGpuPathPrefix();
        if (pathPrefix == null) return null;
        String govPath = pathPrefix + (pathPrefix.contains("devfreq") ? "governor" : "gpu_governor");
        String gov = mSysfs.readSysfs(govPath).trim();
        return new GpuSettings(gov, 0, 0);
    }

    private MemorySettings captureCurrentMemorySettings() {
    String blockDevice = findBlockDevice();
    IoSchedulerSettings io;
    if (blockDevice != null) {
        io = new IoSchedulerSettings( extractCurrentAlgo(mSysfs.readSysfs(blockDevice + "/queue/scheduler")), mSysfs.readSysfsInt(blockDevice + "/queue/read_ahead_kb", 0));
    } else {
        io = new IoSchedulerSettings("", 0);
    }
    return new MemorySettings(
            mSysfs.readSysfsInt(MemoryFragment.VM_SWAPPINESS, 60),
            mSysfs.readSysfs(MemoryFragment.TCP_CONGESTION).trim(),
            io,
            mSysfs.readSysfsInt(MemoryFragment.VM_DIRTY_RATIO, 20),
            mSysfs.readSysfsInt(MemoryFragment.VM_DIRTY_BG_RATIO, 10),
            mSysfs.readSysfsInt(MemoryFragment.VM_VFS_CACHE_PRESSURE, 100)
    );
}

    private String extractCurrentAlgo(String line) {
        if (line == null || line.isEmpty()) return "";
        Matcher matcher = Pattern.compile("\\[(.*?)\\]").matcher(line);
        if (matcher.find() && matcher.groupCount() >= 1) return matcher.group(1);
        String[] parts = line.split(" ");
        return parts.length > 0 ? parts[0] : "";
    }

    private String determineGpuPathPrefix() {
         if (mSysfs.sysfsExists("/sys/kernel/gpu/gpu_governor")) {
             return "/sys/kernel/gpu/";
         } else if (mSysfs.sysfsExists("/sys/devices/platform/17000000.gpu/devfreq/devfreq0/governor")) {
             return "/sys/devices/platform/17000000.gpu/devfreq/devfreq0/";
         } else if (mSysfs.sysfsExists("/sys/class/devfreq/devfreq0/governor")) {
             return "/sys/class/devfreq/devfreq0/";
         }
        return null;
    }

    @Override
    public void onRestore(BackupFile backupFile) {
        if (backupFile.getType() == BackupFile.BackupType.BOOT_IMAGE) {
            confirmRestoreBootImage(backupFile.getFile());
        } else if (backupFile.getType() == BackupFile.BackupType.RECOVERY_IMAGE) {
            confirmRestoreRecoveryImage(backupFile.getFile());
        } else if (backupFile.getType() == BackupFile.BackupType.CONFIG) {
            confirmImportConfig(backupFile.getFile());
        }
    }

    @Override
    public void onDelete(BackupFile backupFile) {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_delete_backup_q)
                .setMessage(getString(R.string.toast_delete_backup_message, backupFile.getName()))
                .setPositiveButton(R.string.dialog_delete, (dialog, which) -> {
                    mExecutor.submit(() -> {
                        boolean deleted = backupFile.getFile().delete();
                        showToast(deleted ? getString(R.string.toast_backup_deleted) : getString(R.string.toast_backup_delete_failed));
                        if (deleted) loadBackupFiles();
                    });
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    @Override
    public void onShare(BackupFile backupFile) {
        if (getContext() == null) return;
        try {
            Uri fileUri = FileProvider.getUriForFile(getContext(), BuildConfig.APPLICATION_ID + ".fileprovider", backupFile.getFile());
            Intent shareIntent = new Intent();
            shareIntent.setAction(Intent.ACTION_SEND);
            shareIntent.putExtra(Intent.EXTRA_STREAM, fileUri);
            shareIntent.setType("*/*");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, getString(R.string.backup_share)));
        } catch (Exception e) {
            showToast(getString(R.string.toast_share_error, e.getMessage()));
        }
    }

    @Override
    public void onDestroyView() {
        if (binding != null && binding.settingsScrollView != null) {
            mScrollPosition = new int[]{binding.settingsScrollView.getScrollX(), binding.settingsScrollView.getScrollY()};
        }

        super.onDestroyView();
        if (mProgressDialog != null && mProgressDialog.isShowing()) {
            mProgressDialog.dismiss();
        }
        if (getContext() != null) {
            try {
                requireActivity().unregisterReceiver(mDownloadReceiver);
            } catch (IllegalArgumentException e) {
            }
        }
        mDownloadProgressHandler.removeCallbacks(mDownloadProgressChecker);
        binding = null;

        mExecutor.shutdown();
        try {
            if (!mExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                mExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            mExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private boolean writeAndVerify_Normal(String path, String value) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (!mSysfs.sysfsExists(path)) {
            return true;
        }

        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            boolean writeSuccess = mRootUtils.writeToFile(path, value);
            if (!writeSuccess) {

                if (attempt < maxRetries) {
                    try { Thread.sleep(WRITE_VERIFY_DELAY_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    continue;
                } else {

                    return false;
                }
            }
            try { Thread.sleep(WRITE_VERIFY_DELAY_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            mSysfs.clearCache(path);
            String readValue = mSysfs.readSysfs(path).trim();
            String expectedValue = value.trim();
            boolean verified = readValue.contains(expectedValue);
            if (verified) {

                return true;
            } else {

                if (attempt < maxRetries) try { Thread.sleep(WRITE_VERIFY_DELAY_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }

        return false;
    }

    private void restoreBootImageInternal(File imageFile) {
        showProgress(getString(R.string.toast_restoring_boot));
        mExecutor.submit(() -> {
            String command = "dd if=" + imageFile.getAbsolutePath() + " of=" + BOOT_PARTITION + " bs=4096";
            mRootUtils.executeCommand(command);
            mRootUtils.executeCommand("sync");
            hideProgress();
            showToast(getString(R.string.toast_restore_complete));
            mRootUtils.executeCommand("reboot");
        });
    }

    private void restoreRecoveryImageInternal(File imageFile) {
        showProgress(getString(R.string.toast_restoring_recovery));
        mExecutor.submit(() -> {
            String command = "dd if=" + imageFile.getAbsolutePath() + " of=" + RECOVERY_PARTITION + " bs=4096";
            mRootUtils.executeCommand(command);
            mRootUtils.executeCommand("sync");
            hideProgress();
            showToast(getString(R.string.toast_restore_complete));
            mRootUtils.executeCommand("reboot");
        });
    }

    private void confirmImportConfig(File configFile) {
        if (getContext() == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.toast_import_config_q)
                .setMessage(getString(R.string.toast_import_config_message, configFile.getName()))
                .setPositiveButton(R.string.toast_import_config_button, (d, w) -> importConfigInternal(configFile))
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void importConfigInternal(File configFile) {
        showProgress(getString(R.string.toast_importing_config));
        mExecutor.submit(() -> {
            try (Reader reader = new FileReader(configFile)) {
                AppConfig config = mGson.fromJson(reader, AppConfig.class);
                if (config == null) throw new IOException(getString(R.string.error_invalid_file));
                if (config.getAppSettings() != null) {
                    mPrefsManager.setApplyOnBoot(config.getAppSettings().applyOnBoot);
                }
                SystemProfile tempProfile = new SystemProfile.Builder()
                        .setName("import")
                        .setCpuSettings(config.getCpuSettings())
                        .setGpuSettings(config.getGpuSettings())
                        .setMemorySettings(config.getMemorySettings())
                        .build();

                boolean success = com.freerunner.kernelmanager.utils.ProfileApplier.applyProfile(tempProfile, getContext());
                hideProgress();
                showToast(getString(R.string.toast_config_imported));
            } catch (IOException | JsonSyntaxException e) {
                hideProgress();
                showToast(getString(R.string.toast_import_failed_msg, e.getMessage()));
            } finally {
                if (getActivity() != null && configFile.getParentFile().equals(getActivity().getCacheDir())) {
                    configFile.delete();
                }
            }
        });
    }

    private void backupRootModules() {
        showProgress("Backing up root modules...");
        mExecutor.submit(() -> {
            boolean success = KsuSystem.backupModules();
            hideProgress();

            if (success) {
                showToast("Modules backed up to /data/adb/ksu/backup/modules/");
            } else {
                showToast("Failed to backup modules.");
            }
        });
    }

    private void navigateToRootProfileFragment() {
    if (getActivity() != null) {
        getActivity().getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new RootProfileFragment())
                .addToBackStack(null)
                .commit();
    }
}

    private void performDirectInstall(Uri uri) {
        showProgress("Performing Direct Install...");
        mExecutor.submit(() -> {
            String zipPath = copyUriToCache(uri, "zip");
            if (zipPath == null) { hideProgress(); return; }

            String installPath = "/data/local/tmp/update.zip";
            mRootUtils.executeCommand("cp \"" + zipPath + "\" " + installPath);
            mRootUtils.executeCommand("chmod 644 " + installPath);

            new File(zipPath).delete();
            String cmd = "/data/adb/ksu/bin/ksud install \"" + installPath + "\"";
            String output = mRootUtils.executeCommand(cmd);

            hideProgress();

            mHandler.post(() -> {
                if (output.contains("Success") || output.contains("done")) {
                    new AlertDialog.Builder(requireContext())
                        .setTitle("Install Successful")
                        .setMessage("The update has been installed to the active boot slot.\n\n" + output)
                        .setPositiveButton("Reboot", (d,w) -> mRootUtils.executeCommand("reboot"))
                        .setNegativeButton("Close", null)
                        .show();
                } else {
                    new AlertDialog.Builder(requireContext())
                        .setTitle("Install Failed")
                        .setMessage("Output:\n" + output)
                        .setPositiveButton("Close", null)
                        .show();
                }
            });
        });
    }

    private void performUninstall() {
        new AlertDialog.Builder(requireContext())
            .setTitle("Uninstall Root?")
            .setMessage("This will restore the stock boot image and remove root access. The device will reboot automatically.")
            .setPositiveButton("Uninstall", (d, w) -> {
                showProgress("Uninstalling...");
                mExecutor.submit(() -> {
                    String cmd = "/data/adb/ksu/bin/ksud install --uninstall";
                    String result = mRootUtils.executeCommand(cmd);

                    hideProgress();
                    mHandler.post(() -> {
                        Toast.makeText(getContext(), "Uninstall command executed. Rebooting...", Toast.LENGTH_LONG).show();
                        new Handler().postDelayed(() -> mRootUtils.executeCommand("reboot"), 2000);
                    });
                });
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private boolean writeAndVerify_Special(String path, String value) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (!mSysfs.sysfsExists(path)) {
            return true;
        }

        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            boolean writeSuccess = mRootUtils.executeWriteCommand(path, value);
            if (!writeSuccess) {

                if (attempt < maxRetries) {
                    try { Thread.sleep(WRITE_VERIFY_DELAY_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                    continue;
                } else {

                    return false;
                }
            }
            try { Thread.sleep(WRITE_VERIFY_DELAY_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            mSysfs.clearCache(path);
            String readValue = mSysfs.readSysfs(path).trim();
            String expectedValue = value.trim();
            boolean verified = extractCurrentAlgo(readValue).equalsIgnoreCase(expectedValue);
            if (verified) {

                return true;
            } else {

                if (attempt < maxRetries) try { Thread.sleep(WRITE_VERIFY_DELAY_MS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }

        return false;
    }
}
