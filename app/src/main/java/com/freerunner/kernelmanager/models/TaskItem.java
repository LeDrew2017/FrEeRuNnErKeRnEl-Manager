package com.freerunner.kernelmanager.models;

public class TaskItem {
    private final String pid;
    private final String user;
    private final String cpu;
    private final String mem;
    private final String name;

    public TaskItem(String pid, String user, String cpu, String mem, String name) {
        this.pid = pid;
        this.user = user;
        this.cpu = cpu;
        this.mem = mem;
        this.name = name;
    }

    public String getPid() {
        return pid;
    }

    public String getUser() {
        return user;
    }

    public String getCpu() {
        return cpu;
    }

    public String getMem() {
        return mem;
    }

    public String getName() {
        return name;
    }
}
