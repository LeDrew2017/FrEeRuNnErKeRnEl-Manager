package com.freerunner.kernelmanager;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.freerunner.kernelmanager.databinding.ActivityMainBinding;
import com.freerunner.kernelmanager.fragments.CpuFragment;
import com.freerunner.kernelmanager.fragments.DashboardFragment;
import com.freerunner.kernelmanager.fragments.GpuFragment;
import com.freerunner.kernelmanager.fragments.MemoryFragment;
import com.freerunner.kernelmanager.fragments.SettingsFragment;
import com.freerunner.kernelmanager.utils.DeviceValidator;
import com.freerunner.kernelmanager.utils.LogManager;
import com.freerunner.kernelmanager.utils.Natives;
import com.topjohnwu.superuser.Shell;

import timber.log.Timber;

public class MainActivity extends AppCompatActivity implements DeviceValidator.ValidationCallback {

    private ActivityMainBinding binding;
    private LogManager mLogManager;
    private AlertDialog mLoadingDialog;
    private TextView mLoadingDialogTextView;

    private static final int PERMISSION_REQUEST_CODE_STORAGE = 100;
    private static final int PERMISSION_REQUEST_CODE_NOTIFICATIONS = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        mLogManager = LogManager.getInstance();

        if (savedInstanceState == null) {
            checkPermissionsAndValidate();
        }

        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            Fragment selectedFragment = null;
            int itemId = item.getItemId();
            if (itemId == R.id.nav_dashboard) {
                selectedFragment = new DashboardFragment();
            } else if (itemId == R.id.nav_cpu) {
                selectedFragment = new CpuFragment();
            } else if (itemId == R.id.nav_gpu) {
                selectedFragment = new GpuFragment();
            } else if (itemId == R.id.nav_memory) {
                selectedFragment = new MemoryFragment();
            } else if (itemId == R.id.nav_settings) {
                selectedFragment = new SettingsFragment();
            }

            if (selectedFragment != null) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, selectedFragment)
                        .commit();
            }
            return true;
        });
    }

    private void checkPermissionsAndValidate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.permission_required_title)
                        .setMessage(R.string.permission_required_message)
                        .setPositiveButton(R.string.grant, (dialog, which) -> {
                            try {
                                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                                intent.addCategory("android.intent.category.DEFAULT");
                                intent.setData(Uri.parse(String.format("package:%s", getPackageName())));
                                startActivityForResult(intent, PERMISSION_REQUEST_CODE_STORAGE);
                            } catch (Exception e) {
                                Intent intent = new Intent();
                                intent.setAction(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                                startActivityForResult(intent, PERMISSION_REQUEST_CODE_STORAGE);
                            }
                        })
                        .setNegativeButton(R.string.exit, (dialog, which) -> finish())
                        .setCancelable(false)
                        .show();
            } else {
                requestNotificationPermission();
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, PERMISSION_REQUEST_CODE_STORAGE);
            } else {
                requestNotificationPermission();
            }
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, PERMISSION_REQUEST_CODE_NOTIFICATIONS);
            } else {
                startDeviceValidation();
            }
        } else {
            startDeviceValidation();
        }
    }

    private void startDeviceValidation() {
        showLoadingDialog(getString(R.string.dialog_validating_device));
        DeviceValidator.getInstance().validate(this);
    }

    @Override
    public void onValidationComplete(boolean isDeviceSupported, boolean isKernelCompatible) {
        dismissLoadingDialog();

        if (!isDeviceSupported) {
            showErrorDialog(getString(R.string.error_device_not_supported));
            return;
        }

        if (!isKernelCompatible) {
            showErrorDialog(getString(R.string.error_kernel_not_compatible));
            return;
        }

        checkRoot();
    }

    private void checkRoot() {
        showLoadingDialog(getString(R.string.dialog_checking_root));
        boolean hasRoot = com.freerunner.kernelmanager.utils.RootManager.hasRoot();
        if (!hasRoot) {
            Shell.getShell(shell -> {
                dismissLoadingDialog();
                if (shell.isRoot()) {
                    loadDashboard();
                } else {
                    showErrorDialog(getString(R.string.error_root_required));
                }
            });
        } else {
            dismissLoadingDialog();
            loadDashboard();
        }
    }

    private void loadDashboard() {
        if (binding != null) {
            binding.bottomNavigation.setSelectedItemId(R.id.nav_dashboard);
        }
    }

    private void showErrorDialog(String message) {
        if (!isFinishing()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.error_title)
                    .setMessage(message)
                    .setPositiveButton(R.string.exit, (dialog, which) -> finish())
                    .setCancelable(false)
                    .show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PERMISSION_REQUEST_CODE_STORAGE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (Environment.isExternalStorageManager()) {
                    requestNotificationPermission();
                } else {
                    startDeviceValidation();
                }
            } else {
                Toast.makeText(this, R.string.toast_storage_permission_required, Toast.LENGTH_LONG).show();
                finish();
            }
        } else if (requestCode == PERMISSION_REQUEST_CODE_NOTIFICATIONS) {
            startDeviceValidation();
        }
    }

    private void showLoadingDialog(String message) {
        if (mLoadingDialog == null && !isFinishing()) {
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            LayoutInflater inflater = this.getLayoutInflater();
            View dialogView = inflater.inflate(R.layout.dialog_loading, null);
            mLoadingDialogTextView = dialogView.findViewById(R.id.loading_text);
            builder.setView(dialogView);
            builder.setCancelable(false);
            mLoadingDialog = builder.create();
        }
        if (mLoadingDialogTextView != null) {
            mLoadingDialogTextView.setText(message);
        }
        if (!isFinishing() && mLoadingDialog != null && !mLoadingDialog.isShowing()) {
            try {
                mLoadingDialog.show();
            } catch (Exception e) {}
        }
    }

    private void dismissLoadingDialog() {
        if (mLoadingDialog != null && mLoadingDialog.isShowing()) {
            try {
                mLoadingDialog.dismiss();
            } catch (Exception e) {}
        }
    }
}
