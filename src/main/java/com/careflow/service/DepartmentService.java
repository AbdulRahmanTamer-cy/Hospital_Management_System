package com.careflow.service;

import com.careflow.common.IdGenerator;
import com.careflow.common.Result;
import com.careflow.common.Validation;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Permission;
import com.careflow.model.Department;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.repository.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Manages clinical departments. A department is data, so opening a new one (e.g. Oncology) needs
 * no code change anywhere else in the system.
 */
public final class DepartmentService {

    private final Repository<Department> departments;
    private final AccessGuard access;
    private final ActivityLog activity;
    private final EventBus events;

    public DepartmentService(Repository<Department> departments, AccessGuard access, ActivityLog activity, EventBus events) {
        this.departments = departments;
        this.access = access;
        this.activity = activity;
        this.events = events;
    }

    public List<Department> all() {
        return departments.findAll().stream().sorted(Comparator.comparing(Department::getName)).toList();
    }

    public List<Department> active() {
        return all().stream().filter(Department::isActive).toList();
    }

    public Optional<Department> find(String id) {
        return departments.findById(id);
    }

    public String nameOf(String id) {
        return find(id).map(Department::getName).orElse("Unknown department");
    }

    public Result<Department> add(String name, String description) {
        access.require(Permission.MANAGE_DEPARTMENTS);
        Validation v = validate(name, null);
        if (v.hasErrors()) {
            return v.toFailure();
        }
        String id = IdGenerator.next("DEP-", 1, departments.ids(), 2);
        Department department = new Department(id, name.trim(), description == null ? "" : description.trim());
        departments.save(department);
        activity.record(ActivityCategory.SYSTEM, "Opened department " + department.getName());
        events.publish(EventTopic.DIRECTORY, "Department added");
        return Result.ok(department);
    }

    public Result<Department> update(String id, String name, String description) {
        access.require(Permission.MANAGE_DEPARTMENTS);
        Department department = departments.findById(id).orElse(null);
        if (department == null) {
            return Result.fail("Department not found.");
        }
        Validation v = validate(name, id);
        if (v.hasErrors()) {
            return v.toFailure();
        }
        department.setName(name.trim());
        department.setDescription(description == null ? "" : description.trim());
        departments.save(department);
        events.publish(EventTopic.DIRECTORY, "Department updated");
        return Result.ok(department);
    }

    public Result<Department> setActive(String id, boolean active) {
        access.require(Permission.MANAGE_DEPARTMENTS);
        Department department = departments.findById(id).orElse(null);
        if (department == null) {
            return Result.fail("Department not found.");
        }
        department.setActive(active);
        departments.save(department);
        activity.record(ActivityCategory.SYSTEM, (active ? "Reopened " : "Closed ") + "department " + department.getName());
        events.publish(EventTopic.DIRECTORY, "Department updated");
        return Result.ok(department);
    }

    private Validation validate(String name, String ignoreId) {
        Validation v = new Validation();
        v.check(!Validation.isBlank(name) && name.trim().length() >= 3, "Department name must be at least 3 characters.");
        if (!Validation.isBlank(name)) {
            boolean taken = departments.findAll().stream()
                    .anyMatch(d -> !d.getId().equals(ignoreId) && d.getName().equalsIgnoreCase(name.trim()));
            v.check(!taken, "A department called " + name.trim() + " already exists.");
        }
        return v;
    }
}
