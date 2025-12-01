package com.freerunner.kernelmanager.models;

import java.io.File;

public class BackupFile {
    public enum BackupType {
        CONFIG,
        BOOT_IMAGE,
        RECOVERY_IMAGE,
        UNKNOWN
    }

    private final File file;
    private final BackupType type;

    public BackupFile(File file) {
        this.file = file;

        String name = file.getName();
        if (name.startsWith("full_config_") && name.endsWith(".json")) {
            this.type = BackupType.CONFIG;
        } else if (name.startsWith("boot_backup_") && name.endsWith(".img")) {
            this.type = BackupType.BOOT_IMAGE;
        } else if (name.startsWith("recovery_backup_") && name.endsWith(".img")) {
            this.type = BackupType.RECOVERY_IMAGE;
        } else {
            this.type = BackupType.UNKNOWN;
        }
    }

    public File getFile() {
        return file;
    }

    public String getName() {
        return file.getName();
    }

    public long getSize() {
        return file.length();
    }

    public BackupType getType() {
        return type;
    }
}
