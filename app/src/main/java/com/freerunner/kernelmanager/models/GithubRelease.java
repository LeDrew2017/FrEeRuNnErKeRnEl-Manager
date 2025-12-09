package com.freerunner.kernelmanager.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class GithubRelease {

    @SerializedName("tag_name")
    private String tagName;

    @SerializedName("name")
    private String name;

    @SerializedName("body")
    private String body;

    @SerializedName("assets")
    private List<GithubAsset> assets;

    public String getTagName() {
        return tagName;
    }

    public String getName() {
        return name;
    }

    public String getBody() {
        return body;
    }

    public List<GithubAsset> getAssets() {
        return assets;
    }
}
