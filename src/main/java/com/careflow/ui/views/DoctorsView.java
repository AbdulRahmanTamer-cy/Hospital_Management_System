package com.careflow.ui.views;

import com.careflow.common.Money;
import com.careflow.enums.Permission;
import com.careflow.model.Department;
import com.careflow.model.Doctor;
import com.careflow.model.WorkingHours;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatusBadge;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Doctor directory and departments. Departments are data, so new ones are added here without
 * any code change; closing a department or deactivating a doctor stops new bookings.
 */
public final class DoctorsView extends View {

    private enum Tab { DOCTORS, DEPARTMENTS }

    private final Segmented<Tab> tabs = new Segmented<>();
    private final StackPane content = new StackPane();
    private DataTable<Doctor> doctors;
    private DataTable<Department> departments;
    private VBox doctorsCard;
    private VBox departmentsCard;

    public DoctorsView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        tabs.add("Doctors", Tab.DOCTORS).add("Departments", Tab.DEPARTMENTS).onSelect(t -> showTab());

        doctors = new DataTable<Doctor>(new EmptyState(Feather.USERS, "No doctors yet", "Add the first doctor to start booking."))
                .node("Doctor", d -> Ui.hbox(10, new Avatar(d.getFullName()), Ui.twoLine(d.getFullName(), d.getSpecialty())), 250)
                .text("Department", d -> ctx.app().departments().nameOf(d.getDepartmentId()), 150)
                .node("Schedule", d -> Ui.twoLine(days(d), hoursText(d)), 220)
                .node("Fee", d -> Ui.twoLine(Money.format(d.getConsultationFee()), d.getSlotMinutes() + " min visits"), 120)
                .node("Status", d -> StatusBadge.active(d.isActive()), 100)
                .actions(this::doctorActions, 150)
                .maxRows(14);

        departments = new DataTable<Department>(new EmptyState(Feather.GRID, "No departments", "Add a department first."))
                .node("Department", d -> Ui.twoLine(d.getName(), d.getId()), 200)
                .text("Description", Department::getDescription, 360)
                .text("Doctors", d -> String.valueOf(ctx.app().doctors().inDepartment(d.getId()).size()), 80)
                .node("Status", d -> StatusBadge.active(d.isActive()), 100)
                .actions(this::departmentActions, 150)
                .maxRows(14);

        Button addDoctor = Ui.outline("Add doctor", Feather.USER_PLUS);
        addDoctor.getStyleClass().add("btn-sm");
        addDoctor.setOnAction(e -> DoctorFormDialog.open(ctx, null));
        show(addDoctor, ctx.can(Permission.MANAGE_DOCTORS));
        Button addDepartment = Ui.outline("Add department", Feather.PLUS);
        addDepartment.getStyleClass().add("btn-sm");
        addDepartment.setOnAction(e -> departmentForm(null));
        show(addDepartment, ctx.can(Permission.MANAGE_DEPARTMENTS));

        doctorsCard = Ui.flushCard(Ui.cardHeader("Doctors", "Inactive doctors keep their history but cannot be booked.", addDoctor), doctors);
        departmentsCard = Ui.flushCard(Ui.cardHeader("Departments", "Closed departments are hidden from booking.", addDepartment),
                departments);

        refreshOn(EventTopic.DIRECTORY);
        refresh();
        showTab();
        return page(Ui.pageHeader("Doctors & departments", "Who works here, when they see patients and what they charge.", tabs),
                content);
    }

    private void showTab() {
        content.getChildren().setAll(tabs.selected() == Tab.DOCTORS ? doctorsCard : departmentsCard);
    }

    @Override
    protected void refresh() {
        doctors.setRows(ctx.app().doctors().all());
        departments.setRows(ctx.app().departments().all());
    }

    private static String days(Doctor doctor) {
        // The hospital week starts on Saturday.
        return doctor.getSchedule().stream()
                .sorted(Comparator.comparingInt(h -> (h.day().getValue() + 1) % 7))
                .map(h -> h.day().getDisplayName(TextStyle.SHORT, Locale.ENGLISH))
                .collect(Collectors.joining(", "));
    }

    private static String hoursText(Doctor doctor) {
        List<String> distinct = doctor.getSchedule().stream().map(DoctorsView::range).distinct().toList();
        return distinct.size() == 1 ? distinct.get(0) : "Varies by day";
    }

    private static String range(WorkingHours hours) {
        return hours.start() + " - " + hours.end();
    }

    private Node doctorActions(Doctor doctor) {
        HBox box = Ui.hbox(4);
        if (!ctx.can(Permission.MANAGE_DOCTORS)) {
            return box;
        }
        Button toggle = Ui.button(doctor.isActive() ? "Deactivate" : "Activate", null, "btn-ghost", "btn-sm");
        toggle.setOnAction(e -> ctx.open(ModalDialog.confirm(
                (doctor.isActive() ? "Deactivate " : "Reactivate ") + doctor.getFullName() + "?",
                doctor.isActive() ? "New appointments can no longer be booked with this doctor. Existing ones stay as they are."
                        : "The doctor can be booked again.",
                doctor.isActive() ? "Deactivate" : "Reactivate", doctor.isActive(),
                () -> ctx.perform(() -> ctx.app().doctors().setActive(doctor.getId(), !doctor.isActive()),
                        doctor.isActive() ? "Doctor deactivated" : "Doctor reactivated", Doctor::getFullName))));
        Button edit = Ui.iconButton(Feather.EDIT_2, "Edit doctor");
        edit.setOnAction(e -> DoctorFormDialog.open(ctx, doctor));
        box.getChildren().addAll(toggle, edit);
        return box;
    }

    private Node departmentActions(Department department) {
        HBox box = Ui.hbox(4);
        if (!ctx.can(Permission.MANAGE_DEPARTMENTS)) {
            return box;
        }
        Button toggle = Ui.button(department.isActive() ? "Close" : "Reopen", null, "btn-ghost", "btn-sm");
        toggle.setOnAction(e -> ctx.open(ModalDialog.confirm(
                (department.isActive() ? "Close " : "Reopen ") + department.getName() + "?",
                department.isActive() ? "Its doctors stay in the directory, but the department is hidden when adding doctors."
                        : "The department becomes available again.",
                department.isActive() ? "Close department" : "Reopen", department.isActive(),
                () -> ctx.perform(() -> ctx.app().departments().setActive(department.getId(), !department.isActive()),
                        department.isActive() ? "Department closed" : "Department reopened", Department::getName))));
        Button edit = Ui.iconButton(Feather.EDIT_2, "Edit department");
        edit.setOnAction(e -> departmentForm(department));
        box.getChildren().addAll(toggle, edit);
        return box;
    }

    private void departmentForm(Department existing) {
        boolean editing = existing != null;
        ModalDialog dialog = new ModalDialog(editing ? "Edit department" : "Add department",
                editing ? existing.getName() : "It becomes available for doctors and bookings immediately.", 480);
        TextField name = Forms.text("e.g. Ophthalmology", editing ? existing.getName() : "");
        TextArea description = new TextArea(editing ? existing.getDescription() : "");
        description.setPromptText("What the department treats");
        description.setWrapText(true);
        description.setPrefRowCount(3);
        dialog.body(Forms.field("Name *", name), Forms.field("Description", description));
        dialog.cancelAction();
        dialog.primaryAction(editing ? "Save changes" : "Add department", () -> {
            if (editing) {
                ctx.submit(dialog, () -> ctx.app().departments().update(existing.getId(), name.getText(), description.getText()),
                        "Department updated", Department::getName, d -> { });
            } else {
                ctx.submit(dialog, () -> ctx.app().departments().add(name.getText(), description.getText()),
                        "Department added", Department::getName, d -> { });
            }
        });
        ctx.open(dialog);
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
