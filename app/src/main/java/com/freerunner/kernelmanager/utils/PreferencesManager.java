package com.freerunner.kernelmanager.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.freerunner.kernelmanager.models.RootTemplate;
import com.freerunner.kernelmanager.models.SystemProfile;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import timber.log.Timber;

public class PreferencesManager {

    private static volatile PreferencesManager INSTANCE;
    private SharedPreferences mSharedPreferences;
    private final Gson mGson;

    private static final String PREF_FILE_NAME = "kernel_manager_prefs";
    private static final String KEY_APPLY_ON_BOOT = "apply_on_boot_enabled";
    private static final String KEY_BOOT_PROFILE = "boot_profile_json";
    private static final String KEY_CUSTOM_PROFILES = "custom_profiles_map_json";
    private static final String KEY_BATTERY_MONITOR_ENABLED = "battery_monitor_enabled";
    private static final String KEY_LOGGING_ENABLED = "logging_enabled";
    private static final String KEY_ACTIVE_PROFILE_NAME = "active_profile_name";
    private static final String KEY_ROOT_TEMPLATES = "root_templates_list_json";

    private PreferencesManager(Context context) {
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();

            mSharedPreferences = EncryptedSharedPreferences.create(
                    context,
                    PREF_FILE_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
             Timber.i("EncryptedSharedPreferences initialized successfully.");

        } catch (GeneralSecurityException | IOException e) {
            Timber.e(e, "Could not create encrypted shared preferences. Falling back to standard (unencrypted).");
            mSharedPreferences = context.getSharedPreferences(PREF_FILE_NAME + "_unencrypted", Context.MODE_PRIVATE);
        }
        this.mGson = new Gson();
    }

    public static PreferencesManager getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (PreferencesManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new PreferencesManager(context.getApplicationContext());
                }
            }
        }
        return INSTANCE;
    }

    public void setApplyOnBoot(boolean enabled) {
        mSharedPreferences.edit().putBoolean(KEY_APPLY_ON_BOOT, enabled).apply();
    }

    public boolean isApplyOnBootEnabled() {
        return mSharedPreferences.getBoolean(KEY_APPLY_ON_BOOT, false);
    }

    public boolean isBootServiceEnabled() {
        return isApplyOnBootEnabled();
    }

    public void saveCurrentSettingsAsBootProfile(SystemProfile profile) {
        String profileJson = mGson.toJson(profile);
        mSharedPreferences.edit().putString(KEY_BOOT_PROFILE, profileJson).apply();
        Timber.i("Current settings saved as boot profile.");
    }

    @Nullable
    public SystemProfile loadBootProfile() {
        String profileJson = mSharedPreferences.getString(KEY_BOOT_PROFILE, null);
        if (profileJson == null) {
            Timber.w("No boot profile found to load.");
            return null;
        }
        try {
            return mGson.fromJson(profileJson, SystemProfile.class);
        } catch (JsonSyntaxException e) {
            Timber.e(e, "Failed to parse boot profile JSON.");
            return null;
        }
    }

    public void saveCustomProfiles(Map<String, SystemProfile> profiles) {
        String profilesJson = mGson.toJson(profiles);
        mSharedPreferences.edit().putString(KEY_CUSTOM_PROFILES, profilesJson).apply();
        Timber.i("Saved %d custom profiles.", profiles.size());
    }

    @NonNull
    public Map<String, SystemProfile> loadCustomProfiles() {
        String profilesJson = mSharedPreferences.getString(KEY_CUSTOM_PROFILES, null);
        if (profilesJson == null) {
            Timber.i("No custom profiles found, returning new map.");
            return new HashMap<>();
        }
        try {
            Type type = new TypeToken<HashMap<String, SystemProfile>>() {}.getType();
            Map<String, SystemProfile> profiles = mGson.fromJson(profilesJson, type);
            if (profiles != null) {
                return profiles;
            }
        } catch (JsonSyntaxException e) {
            Timber.e(e, "Failed to parse custom profiles JSON.");
        }
        return new HashMap<>();
    }

    public void saveRootTemplates(List<RootTemplate> templates) {
        String json = mGson.toJson(templates);
        mSharedPreferences.edit().putString(KEY_ROOT_TEMPLATES, json).apply();
    }

    @NonNull
    public List<RootTemplate> loadRootTemplates() {
        String json = mSharedPreferences.getString(KEY_ROOT_TEMPLATES, null);
        if (json == null) return new ArrayList<>();
        try {
            Type type = new TypeToken<List<RootTemplate>>() {}.getType();
            List<RootTemplate> templates = mGson.fromJson(json, type);
            return templates != null ? templates : new ArrayList<>();
        } catch (JsonSyntaxException e) {
            return new ArrayList<>();
        }
    }

    public void setBatteryMonitorEnabled(boolean enabled) {
        mSharedPreferences.edit().putBoolean(KEY_BATTERY_MONITOR_ENABLED, enabled).apply();
    }

    public boolean isBatteryMonitorEnabled() {
        return mSharedPreferences.getBoolean(KEY_BATTERY_MONITOR_ENABLED, false);
    }

    public void setLoggingEnabled(boolean enabled) {
        mSharedPreferences.edit().putBoolean(KEY_LOGGING_ENABLED, enabled).apply();
    }

    public boolean isLoggingEnabled() {
        return mSharedPreferences.getBoolean(KEY_LOGGING_ENABLED, false);
    }

    public void setActiveProfileName(String profileName) {
        mSharedPreferences.edit().putString(KEY_ACTIVE_PROFILE_NAME, profileName).apply();
    }

    @Nullable
    public String getActiveProfileName() {
        return mSharedPreferences.getString(KEY_ACTIVE_PROFILE_NAME, null);
    }
}
