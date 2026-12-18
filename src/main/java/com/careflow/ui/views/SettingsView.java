package com.careflow.ui.views;

import com.careflow.enums.Permission;
import com.careflow.model.SystemSettings;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.patterns.strategy.QueueOrderingStrategy;
import com.careflow.patterns.strategy.QueueStrategies;
import com.careflow.repository.DataStore;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.AlertBanner;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.Icons;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hospital-wide settings. The queue strategy picker swaps the {@link QueueOrderingStrategy} used by
 * every queue at runtime (Strategy pattern) without touching the queue code.
 */
public final class SettingsView extends View {

    private final TextField hospitalName = Forms.text("Hospital name");
    private final ComboBox<Integer> maxMissed = Forms.combo(List.of(1, 2, 3, 4, 5),
            n -> n + (n == 1 ? " missed call" : " missed calls"), "Choose");
    private final VBox strategies = Ui.vbox(10);
    private final List<VBox> strategyTiles = new ArrayList<>();
    private String selectedStrategy;

    public SettingsView(ViewContext ctx) {
        super(ctx);
    }

    @Override
    public Node build() {
        boolean manage = ctx.can(Permission.MANAGE_SETTINGS);
        SystemSettings settings = ctx.app().settings().current();
        hospitalName.setText(settings.getHospitalName());
        maxMissed.setValue(settings.getMaxMissedCalls());
        maxMissed.setPrefWidth(220);
        selectedStrategy = settings.getQueueStrategy();
        for (QueueOrderingStrategy strategy : QueueStrategies.all()) {
            VBox tile = Ui.vbox(4, Ui.label(strategy.displayName(), "text-semibold"),
                    Ui.wrapping(strategy.description(), "text-secondary", "text-small"));
            tile.getStyleClass().add("strategy-option");
            tile.setUserData(strategy.key());
            tile.setOnMouseClicked(e -> {
                if (manage) {
                    selectStrategy(strategy.key());
                }
            });
            strategyTiles.add(tile);
            strategies.getChildren().add(tile);
        }
        selectStrategy(selectedStrategy);
        hospitalName.setDisable(!manage);
        maxMissed.setDisable(!manage);

        Button save = Ui.primary("Save settings", Feather.CHECK);
        save.setOnAction(e -> save());
        save.setVisible(manage);
        save.setManaged(manage);

        VBox general = Ui.card(Ui.cardHeader("Hospital", "Shown in the sidebar and on reports."),
                Forms.field("Hospital name", hospitalName));
        VBox queue = Ui.card(Ui.cardHeader("Queue", "How waiting patients are ordered when a doctor calls the next one."),
                strategies,
                Forms.field("Mark as no-show after", maxMissed, "A patient who does not answer is moved back in the queue until then."));

        HBox columns = Ui.hbox(16, Ui.grow(Ui.vbox(16, general, queue)), storageCard());
        columns.setAlignment(Pos.TOP_LEFT);
        HBox footer = Ui.hbox(10, Ui.spacer(), save);

        refreshOn(EventTopic.SETTINGS);
        return page(Ui.pageHeader("Settings", "Hospital-wide preferences and where CareFlow keeps its data."), columns, footer);
    }

    private void selectStrategy(String key) {
        selectedStrategy = key;
        for (VBox tile : strategyTiles) {
            tile.getStyleClass().remove("selected");
            if (key.equals(tile.getUserData())) {
                tile.getStyleClass().add("selected");
            }
        }
    }

    private void save() {
        int missed = maxMissed.getValue() == null ? 0 : maxMissed.getValue();
        ctx.perform(() -> ctx.app().settings().update(hospitalName.getText(), selectedStrategy, missed),
                "Settings saved", s -> "Queue order: " + QueueStrategies.byKey(s.getQueueStrategy()).displayName());
    }

    private VBox storageCard() {
        DataStore data = ctx.app().data();
        VBox card = Ui.card(Ui.cardHeader("Data storage", "Saved as JSON files after every change."));
        card.setPrefWidth(420);
        card.setMinWidth(380);
        if (data.isPersistent()) {
            String path = data.folder().toAbsolutePath().toString();
            Button copy = Ui.iconButton(Feather.COPY, "Copy path");
            copy.setOnAction(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(path);
                Clipboard.getSystemClipboard().setContent(content);
                ctx.overlay().success("Copied", "Data folder path copied to the clipboard.");
            });
            HBox folder = Ui.hbox(10, Icons.of(Feather.FOLDER, 16, "icon-muted"), Ui.grow(Ui.wrapping(path, "text-secondary", "text-small")), copy);
            folder.setAlignment(Pos.CENTER_LEFT);
            folder.getStyleClass().add("mini-stat");
            card.getChildren().add(folder);
        } else {
            card.getChildren().add(new AlertBanner(Tone.AMBER, Feather.ALERT_TRIANGLE, "Not saving to disk",
                    "The data folder could not be used, so changes are kept in memory only and lost on exit."));
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("Patients", data.patients.count());
        counts.put("Doctors", data.doctors.count());
        counts.put("Appointments", data.appointments.count());
        counts.put("Consultations", data.consultations.count());
        counts.put("Prescriptions", data.prescriptions.count());
        counts.put("Invoices", data.invoices.count());
        counts.put("Medications", data.medications.count());
        counts.put("Staff accounts", data.users.count());
        GridPane grid = new GridPane();
        grid.setHgap(20);
        grid.setVgap(10);
        int row = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            grid.add(Ui.label(entry.getKey(), "text-secondary", "text-small"), 0, row);
            grid.add(Ui.label(String.format("%,d", entry.getValue()), "text-medium"), 1, row);
            row++;
        }
        card.getChildren().addAll(Ui.label("Records", "field-label"), grid, Ui.wrapping(
                "Each save writes a temporary file and then replaces the old one, so a crash never leaves a half-written file. "
                        + "Unreadable files are set aside with a .corrupt suffix and reported at start-up.", "text-muted", "text-xs"));
        return card;
    }
}
