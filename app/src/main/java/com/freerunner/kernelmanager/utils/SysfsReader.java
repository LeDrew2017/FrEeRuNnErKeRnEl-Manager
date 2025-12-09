package com.freerunner.kernelmanager.utils;

import androidx.annotation.NonNull;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class SysfsReader {

    private static volatile SysfsReader INSTANCE;
    private final RootUtils mRootUtils;
    private final Map<String, CacheEntry> mCache;
    private final ReentrantLock mLock = new ReentrantLock();

    private static final long TTL_DYNAMIC = 500;
    private static final long TTL_STATIC = 2000;

    private SysfsReader() {
        this.mRootUtils = RootUtils.getInstance();
        this.mCache = new ConcurrentHashMap<>();
    }

    public static SysfsReader getInstance() {
        if (INSTANCE == null) {
            synchronized (SysfsReader.class) {
                if (INSTANCE == null) {
                    INSTANCE = new SysfsReader();
                }
            }
        }
        return INSTANCE;
    }

    @NonNull
    public String readSysfs(String path) {
        long ttl = path.contains("cur_freq") || path.contains("scaling_cur_freq")
            ? TTL_DYNAMIC
            : TTL_STATIC;

        CacheEntry entry = mCache.get(path);
        if (entry != null && !entry.isExpired()) {
            return entry.value;
        }

        String value = mRootUtils.readFromFile(path);

        mLock.lock();
        try {
            CacheEntry existing = mCache.get(path);
            if (existing != null && !existing.isExpired()) {
                return existing.value;
            }

            if (value != null && !value.isEmpty()) {
                mCache.put(path, new CacheEntry(value, ttl));
            } else {
                mCache.remove(path);
            }

            return value;

        } finally {
            mLock.unlock();
        }
    }

    public int readSysfsInt(String path, int defaultValue) {
        String value = readSysfs(path);

        if (value.isEmpty()) {
            return defaultValue;
        }

        try {
            return (int) Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public long readSysfsLong(String path, long defaultValue) {
        String value = readSysfs(path);

        if (value.isEmpty()) {
            return defaultValue;
        }

        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    @NonNull
    public String[] readSysfsArray(String path, String delimiter) {
        String value = readSysfs(path);

        if (value.isEmpty()) {
            return new String[0];
        }

        return value.trim().split(delimiter);
    }

    public boolean sysfsExists(String path) {
        return mRootUtils.fileExists(path);
    }

    public void clearCache() {
        mLock.lock();
        try {
            mCache.clear();
        } finally {
            mLock.unlock();
        }
    }

    public void clearCache(String path) {
         if (path == null) return;
         mLock.lock();
         try {
             mCache.remove(path);
         } finally {
             mLock.unlock();
         }
    }

    private static class CacheEntry {
        final String value;
        final long expiryTime;

        CacheEntry(String value, long ttl) {
            this.value = value;
            this.expiryTime = System.currentTimeMillis() + ttl;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiryTime;
        }
    }
}
