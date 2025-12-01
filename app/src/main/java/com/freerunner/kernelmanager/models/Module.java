package com.freerunner.kernelmanager.models;

public class Module {
    private String id;
    private String name;
    private String version;
    private String author;
    private String description;
    private boolean enabled;
    private boolean hasWebUI;
    private boolean hasActionScript;

    public Module(String id, String name, String version, String author, String description, boolean enabled) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.author = author;
        this.description = description;
        this.enabled = enabled;
        this.hasWebUI = false;
        this.hasActionScript = false;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getVersion() { return version; }
    public String getAuthor() { return author; }
    public String getDescription() { return description; }
    public boolean isEnabled() { return enabled; }
    public boolean hasWebUI() { return hasWebUI; }
    public boolean hasActionScript() { return hasActionScript; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setHasWebUI(boolean hasWebUI) { this.hasWebUI = hasWebUI; }
    public void setHasActionScript(boolean hasActionScript) { this.hasActionScript = hasActionScript; }
}
