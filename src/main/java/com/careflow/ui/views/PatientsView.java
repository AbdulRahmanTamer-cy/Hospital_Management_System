package com.careflow.ui.views;

import com.careflow.enums.Permission;
import com.careflow.model.Patient;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.ui.Formats;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.DataTable;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.SearchInput;
import com.careflow.ui.components.Segmented;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.feather.Feather;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.function.Predicate;

/** Patient directory with search, filters, registration and quick access to patient files. */
public final class PatientsView extends View {

    private enum Filter { ALL, ALLERGIES, THIS_WEEK }

    private final SearchInput search = new SearchInput("Search by name, patient ID or phone", 360);
    private final Segmented<Filter> filter = new Segmented<>();
    private final Label count = Ui.label("", "text-muted", "text-small");
    private DataTable<Patient> table;

    public PatientsView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        boolean canManage = ctx.can(Permission.MANAGE_PATIENTS);
        Button register = Ui.primary("Register patient", Feather.USER_PLUS);
        register.setOnAction(e -> PatientFormDialog.open(ctx, null, p -> ctx.navigator().openPatient(p.getId())));
        register.setVisible(canManage);
        register.setManaged(canManage);

        Button registerEmpty = Ui.outline("Register patient", Feather.USER_PLUS);
        registerEmpty.setOnAction(register.getOnAction());
        registerEmpty.setVisible(canManage);
        table = new DataTable<Patient>(new EmptyState(Feather.USERS, "No patients found",
                "Try a different name, ID or phone number.", registerEmpty))
                .node("Patient", p -> Ui.hbox(10, new Avatar(p.getFullName()), Ui.twoLine(p.getFullName(), p.getId())), 240)
                .node("Contact", p -> Ui.twoLine(p.getPhone(), p.getEmail()), 210)
                .text("Age \u00B7 Gender", p -> p.getAge(ctx.today()) + " \u00B7 " + p.getGender().label(), 110)
                .node("Blood", p -> Ui.label(p.getBloodType() == null ? "-" : p.getBloodType(), "chip"), 70)
                .node("Allergies", this::allergyCell, 190)
                .text("Registered", p -> Formats.date(p.getRegisteredAt().toLocalDate()), 110)
                .actions(this::actions, 170)
                .maxRows(12)
                .onOpen(p -> ctx.navigator().openPatient(p.getId()));

        search.onChange(text -> refresh());
        filter.add("All patients", Filter.ALL).add("With allergies", Filter.ALLERGIES).add("New this week", Filter.THIS_WEEK)
                .onSelect(f -> refresh());

        refreshOn(EventTopic.PATIENTS);
        refresh();
        return page(
                Ui.pageHeader("Patients", "Register patients, keep their details up to date and open their medical file.", register),
                Ui.hbox(12, search, filter, Ui.spacer(), count),
                Ui.flushCard(Ui.cardHeader("Patient directory", "Double-click a row to open the patient file."), table));
    }

    @Override
    protected void refresh() {
        LocalDate weekStart = ctx.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Predicate<Patient> condition = switch (filter.selected()) {
            case ALL -> p -> true;
            case ALLERGIES -> Patient::hasAllergies;
            case THIS_WEEK -> p -> !p.getRegisteredAt().toLocalDate().isBefore(weekStart);
        };
        List<Patient> rows = ctx.app().patients().search(search.text()).stream().filter(condition).toList();
        table.setRows(rows);
        count.setText(rows.size() + " of " + ctx.app().patients().count() + " patients");
    }

    private Node allergyCell(Patient patient) {
        if (!patient.hasAllergies()) {
            return Ui.label("None recorded", "text-muted", "text-small");
        }
        HBox badges = Ui.hbox(6);
        patient.getAllergies().stream().limit(2).forEach(a -> badges.getChildren().add(new StatusBadge(a, Tone.ROSE, false)));
        if (patient.getAllergies().size() > 2) {
            badges.getChildren().add(Ui.label("+" + (patient.getAllergies().size() - 2), "text-muted", "text-small"));
        }
        return badges;
    }

    private Node actions(Patient patient) {
        Button open = Ui.button("Open file", null, "btn-ghost", "btn-sm");
        open.setOnAction(e -> ctx.navigator().openPatient(patient.getId()));
        HBox box = Ui.hbox(4, open);
        if (ctx.can(Permission.MANAGE_PATIENTS)) {
            Button edit = Ui.iconButton(Feather.EDIT_2, "Edit details");
            edit.setOnAction(e -> PatientFormDialog.open(ctx, patient, p -> refresh()));
            box.getChildren().add(edit);
        }
        return box;
    }
}
