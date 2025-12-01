package com.freerunner.kernelmanager.models;

import android.graphics.drawable.Drawable;

public class AppItem {
    private final String name;
    private final String packageName;
    private final Drawable icon;
    private boolean isRootGranted;

    public AppItem(String name, String packageName, Drawable icon, boolean isRootGranted) {
        this.name = name;
        this.packageName = packageName;
        this.icon = icon;
        this.isRootGranted = isRootGranted;
    }

    public String getName() { return name; }
    public String getPackageName() { return packageName; }
    public Drawable getIcon() { return icon; }
    public boolean isRootGranted() { return isRootGranted; }
    public void setRootGranted(boolean rootGranted) { isRootGranted = rootGranted; }
}
