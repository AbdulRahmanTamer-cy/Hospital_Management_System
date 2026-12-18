package com.careflow.ui.views;

import com.careflow.enums.Permission;
import com.careflow.enums.Role;
import com.careflow.model.Doctor;
import com.careflow.model.DoctorUser;
import com.careflow.model.User;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.service.UserService;
import com.careflow.ui.Page;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.StatusBadge;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Staff accounts: create accounts per role, deactivate them and reset passwords. */
public final class UsersView extends View {

    private DataTable<User> table;
    private final HBox roleSummary = Ui.hbox(14);

    public UsersView(ViewContext ctx) {
        super(ctx);
    }

    /** Opens the "add staff account" dialog; also used by the administrator's sidebar shortcut. */
    public static void openCreate(ViewContext ctx) {
        createDialog(ctx);
    }

    @Override
    public Node build() {
        Button add = Ui.primary("Add staff account", Feather.USER_PLUS);
        add.setOnAction(e -> createDialog(ctx));
        add.setVisible(ctx.can(Permission.MANAGE_USERS));
        add.setManaged(add.isVisible());

        table = new DataTable<User>(new EmptyState(Feather.USERS, "No accounts", ""))
                .node("Name", u -> Ui.hbox(10, new Avatar(u.getFullName()), Ui.twoLine(u.getFullName(), "@" + u.getUsername())), 260)
                .node("Role", u -> StatusBadge.of(u.getRole()), 140)
                .text("Linked doctor", u -> u instanceof DoctorUser d ? ctx.app().doctors().nameOf(d.getDoctorId()) : "-", 180)
                .node("Can access", u -> Ui.tooltip(Ui.label(accessSummary(u), "text-secondary"), accessSummary(u)), 300)
                .node("Status", u -> StatusBadge.active(u.isActive()), 100)
                .actions(this::actions, 190)
                .maxRows(14);

        refreshOn(EventTopic.USERS);
        refresh();
        return page(Ui.pageHeader("Users & roles", "Each role sees only the screens and actions it needs.", add),
                roleSummary, Ui.flushCard(Ui.cardHeader("Staff accounts", "Accounts cannot be deleted, only deactivated, "
                        + "so the activity log keeps its history."), table));
    }

    @Override
    protected void refresh() {
        List<User> users = ctx.app().users().all();
        table.setRows(users);
        roleSummary.getChildren().clear();
        for (Role role : Role.values()) {
            long count = users.stream().filter(u -> u.getRole() == role && u.isActive()).count();
            VBox tile = Ui.vbox(4, StatusBadge.of(role), Ui.label(String.valueOf(count), "stat-value-sm"),
                    Ui.label(count == 1 ? "active account" : "active accounts", "text-muted", "text-xs"));
            tile.getStyleClass().add("mini-stat");
            HBox.setHgrow(tile, Priority.ALWAYS);
            tile.setMaxWidth(Double.MAX_VALUE);
            roleSummary.getChildren().add(tile);
        }
    }

    /** The pages this account can open, which is what its role's permissions add up to. */
    private String accessSummary(User user) {
        return Page.visibleTo(user).stream().map(Page::label).collect(Collectors.joining(", "));
    }

    private Node actions(User user) {
        HBox box = Ui.hbox(4);
        if (!ctx.can(Permission.MANAGE_USERS)) {
            return box;
        }
        boolean self = user.getId().equals(ctx.user().getId());
        Button reset = Ui.button("Reset password", null, "btn-ghost", "btn-sm");
        reset.setOnAction(e -> resetDialog(user));
        box.getChildren().add(reset);
        if (!self) {
            Button toggle = Ui.iconButton(user.isActive() ? Feather.USER_X : Feather.USER_CHECK,
                    user.isActive() ? "Deactivate account" : "Reactivate account");
            toggle.setOnAction(e -> ctx.open(ModalDialog.confirm(
                    (user.isActive() ? "Deactivate " : "Reactivate ") + user.getFullName() + "?",
                    user.isActive() ? "They will no longer be able to sign in. Their past actions stay in the records."
                            : "They will be able to sign in again with their current password.",
                    user.isActive() ? "Deactivate" : "Reactivate", user.isActive(),
                    () -> ctx.perform(() -> ctx.app().users().setActive(user.getId(), !user.isActive()),
                            user.isActive() ? "Account deactivated" : "Account reactivated", User::getFullName))));
            box.getChildren().add(toggle);
        }
        return box;
    }

    private void resetDialog(User user) {
        ModalDialog dialog = new ModalDialog("Reset password", user.getFullName() + "  \u00B7  @" + user.getUsername(), 440);
        PasswordField password = new PasswordField();
        password.setPromptText("At least " + UserService.MIN_PASSWORD_LENGTH + " characters");
        dialog.body(Forms.field("New password *", password, "Share it with the user in person."));
        dialog.cancelAction();
        dialog.primaryAction("Reset password", () -> ctx.submit(dialog,
                () -> ctx.app().users().resetPassword(user.getId(), password.getText()),
                "Password reset", u -> u.getFullName() + " can sign in with the new password", u -> { }));
        ctx.open(dialog);
    }

    private static void createDialog(ViewContext ctx) {
        ModalDialog dialog = new ModalDialog("Add staff account", "The role decides which screens the person can use.", 520);
        ComboBox<Role> role = Forms.combo(List.of(Role.values()), Role::label, "Choose role");
        role.setMaxWidth(Double.MAX_VALUE);
        TextField fullName = Forms.text("e.g. Salma Fawzy");
        TextField username = Forms.text("e.g. salma.f");
        PasswordField password = new PasswordField();
        password.setPromptText("At least " + UserService.MIN_PASSWORD_LENGTH + " characters");

        Set<String> linked = ctx.app().users().all().stream().filter(u -> u instanceof DoctorUser)
                .map(u -> ((DoctorUser) u).getDoctorId()).collect(Collectors.toSet());
        List<Doctor> unlinked = ctx.app().doctors().all().stream().filter(d -> !linked.contains(d.getId()))
                .sorted(Comparator.comparing(Doctor::getFullName)).toList();
        ComboBox<Doctor> doctor = Forms.combo(unlinked, d -> d.getFullName() + "  \u00B7  " + d.getId(), "Choose doctor profile");
        doctor.setMaxWidth(Double.MAX_VALUE);
        Label hint = Ui.wrapping(unlinked.isEmpty() ? "Every doctor already has an account. Add the doctor under Doctors first."
                : "Doctor accounts are linked to a doctor profile so they see their own queue.", "text-muted", "text-small");
        VBox doctorBox = Ui.vbox(6, Forms.field("Doctor profile *", doctor), hint);
        doctorBox.setVisible(false);
        doctorBox.setManaged(false);
        role.valueProperty().addListener((obs, old, r) -> {
            boolean isDoctor = r == Role.DOCTOR;
            doctorBox.setVisible(isDoctor);
            doctorBox.setManaged(isDoctor);
            if (isDoctor && doctor.getValue() != null && fullName.getText().isBlank()) {
                fullName.setText(doctor.getValue().getFullName());
            }
        });
        doctor.valueProperty().addListener((obs, old, d) -> {
            if (d != null && (fullName.getText().isBlank() || (old != null && fullName.getText().equals(old.getFullName())))) {
                fullName.setText(d.getFullName());
            }
        });

        dialog.body(Forms.field("Role *", role), doctorBox, Forms.field("Full name *", fullName),
                Forms.row(Forms.field("Username *", username), Forms.field("Password *", password)));
        dialog.cancelAction();
        dialog.primaryAction("Create account", () -> ctx.submit(dialog,
                () -> ctx.app().users().create(role.getValue(), username.getText(), fullName.getText(), password.getText(),
                        doctor.getValue() == null ? null : doctor.getValue().getId()),
                "Account created", u -> u.getFullName() + " can now sign in as @" + u.getUsername(), u -> { }));
        ctx.open(dialog);
    }
}
