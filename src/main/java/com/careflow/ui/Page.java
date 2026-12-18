package com.careflow.ui;

import com.careflow.enums.Permission;
import com.careflow.model.User;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;

import java.util.Arrays;
import java.util.List;

/** Screens of the application, grouped into sidebar sections and gated by a permission. */
public enum Page {
    OVERVIEW("Overview", Feather.HOME, Section.DAILY, Permission.VIEW_DASHBOARD),
    PATIENTS("Patients", Feather.USERS, Section.DAILY, Permission.VIEW_PATIENTS),
    APPOINTMENTS("Appointments", Feather.CALENDAR, Section.DAILY, Permission.VIEW_APPOINTMENTS),
    QUEUE("Queue", Feather.CLOCK, Section.DAILY, Permission.VIEW_QUEUE),
    CONSULTATION("Consultation", Feather.ACTIVITY, Section.CLINICAL, Permission.CONDUCT_CONSULTATION),
    PHARMACY("Pharmacy", Feather.PACKAGE, Section.CLINICAL, Permission.VIEW_INVENTORY),
    BILLING("Billing", Feather.CREDIT_CARD, Section.MANAGEMENT, Permission.VIEW_BILLING),
    REPORTS("Reports", Feather.BAR_CHART_2, Section.MANAGEMENT, Permission.VIEW_REPORTS),
    DOCTORS("Doctors & departments", Feather.LAYERS, Section.MANAGEMENT, Permission.MANAGE_DOCTORS),
    USERS("Users & roles", Feather.SHIELD, Section.MANAGEMENT, Permission.MANAGE_USERS),
    SETTINGS("Settings", Feather.SETTINGS, Section.MANAGEMENT, Permission.MANAGE_SETTINGS);

    /** Sidebar group. */
    public enum Section {
        DAILY("Daily"),
        CLINICAL("Clinical"),
        MANAGEMENT("Management");

        private final String label;

        Section(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final String label;
    private final Ikon icon;
    private final Section section;
    private final Permission permission;

    Page(String label, Ikon icon, Section section, Permission permission) {
        this.label = label;
        this.icon = icon;
        this.section = section;
        this.permission = permission;
    }

    public String label() {
        return label;
    }

    public Ikon icon() {
        return icon;
    }

    public Section section() {
        return section;
    }

    public Permission permission() {
        return permission;
    }

    /** Pages the user's role may open, in sidebar order. */
    public static List<Page> visibleTo(User user) {
        return Arrays.stream(values()).filter(p -> user.can(p.permission())).toList();
    }
}
