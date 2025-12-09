package com.freerunner.kernelmanager.models;

import com.google.gson.annotations.SerializedName;

public class GithubAsset {

    @SerializedName("name")
    private String name;

    @SerializedName("browser_download_url")
    private String downloadUrl;

    @SerializedName("size")
    private long size;

    public String getName() {
        return name;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public long getSize() {
        return size;
    }
}
