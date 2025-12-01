package com.freerunner.kernelmanager.models;

public class SelectableItem<T> {
    private final T item;
    private boolean isSelected;
    private final String title;
    private final String description;

    public SelectableItem(T item, String title, String description) {
        this.item = item;
        this.title = title;
        this.description = description;
        this.isSelected = false;
    }

    public T getItem() { return item; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public boolean isSelected() { return isSelected; }
    public void setSelected(boolean selected) { isSelected = selected; }
}
