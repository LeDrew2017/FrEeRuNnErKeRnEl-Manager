package com.freerunner.kernelmanager.models;

import java.util.ArrayList;
import java.util.List;

public class RootTemplate {
    public String name;
    public int uid;
    public int gid;
    public List<Integer> groups;
    public List<Integer> capabilities;
    public String context;
    public int namespace;

    public RootTemplate(String name) {
        this.name = name;
        this.uid = 0;
        this.gid = 0;
        this.groups = new ArrayList<>();
        this.capabilities = new ArrayList<>();
        this.context = "u:r:su:s0";
        this.namespace = 0;
    }

    public RootTemplate(String name, int uid, int gid, List<Integer> groups, List<Integer> capabilities, String context, int namespace) {
        this.name = name;
        this.uid = uid;
        this.gid = gid;
        this.groups = groups != null ? groups : new ArrayList<>();
        this.capabilities = capabilities != null ? capabilities : new ArrayList<>();
        this.context = context;
        this.namespace = namespace;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getUid() { return uid; }
    public void setUid(int uid) { this.uid = uid; }

    public int getGid() { return gid; }
    public void setGid(int gid) { this.gid = gid; }

    public List<Integer> getGroups() { return groups; }
    public void setGroups(List<Integer> groups) { this.groups = groups; }

    public List<Integer> getCapabilities() { return capabilities; }
    public void setCapabilities(List<Integer> capabilities) { this.capabilities = capabilities; }

    public String getContext() { return context; }
    public void setContext(String context) { this.context = context; }

    public int getNamespace() { return namespace; }
    public void setNamespace(int namespace) { this.namespace = namespace; }
}
