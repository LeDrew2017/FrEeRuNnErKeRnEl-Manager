package com.freerunner.kernelmanager.models;

import android.graphics.drawable.Drawable;

public class AppItem {
    private final String name;
    private final String packageName;
    private final Drawable icon;
    private boolean isRootGranted;
    private boolean isUnmount;
    private boolean hasCustomProfile;

    public AppItem(String name, String packageName, Drawable icon, boolean isRootGranted) {
        this(name, packageName, icon, isRootGranted, false, false);
    }

    public AppItem(String name, String packageName, Drawable icon, boolean isRootGranted, boolean isUnmount, boolean hasCustomProfile) {
        this.name = name;
        this.packageName = packageName;
        this.icon = icon;
        this.isRootGranted = isRootGranted;
        this.isUnmount = isUnmount;
        this.hasCustomProfile = hasCustomProfile;
    }

    public String getName() { return name; }
    public String getPackageName() { return packageName; }
    public Drawable getIcon() { return icon; }
    public boolean isRootGranted() { return isRootGranted; }
    public boolean isRooted() { return isRootGranted; }
    public void setRootGranted(boolean rootGranted) { isRootGranted = rootGranted; }
    public void setRooted(boolean rooted) { isRootGranted = rooted; }

    public boolean isUnmount() { return isUnmount; }
    public void setUnmount(boolean unmount) { isUnmount = unmount; }

    public boolean hasCustomProfile() { return hasCustomProfile; }
    public void setHasCustomProfile(boolean hasCustomProfile) { this.hasCustomProfile = hasCustomProfile; }
}
