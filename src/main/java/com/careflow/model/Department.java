package com.careflow.model;

/**
 * A clinical department. Departments are plain data, so new ones can be added at runtime
 * without touching any business logic (Open/Closed Principle).
 */
public class Department implements Identifiable {

    private String id;
    private String name;
    private String description;
    private boolean active = true;

    private Department() {
        // used by the JSON mapper
    }

    public Department(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return name;
    }
}
