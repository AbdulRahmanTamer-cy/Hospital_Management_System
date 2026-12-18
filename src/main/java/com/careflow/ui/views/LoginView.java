package com.careflow.ui.views;

import com.careflow.AppContext;
import com.careflow.common.Result;
import com.careflow.enums.Role;
import com.careflow.model.User;
import com.careflow.ui.Ui;
import com.careflow.ui.components.AlertBanner;
import com.careflow.ui.components.Forms;
import com.careflow.ui.components.Icons;
import com.careflow.ui.components.StatusBadge;
import com.careflow.ui.components.Tone;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;

import java.util.List;
import java.util.function.Consumer;

/** Sign-in screen with a product hero on the left and the login card on the right. */
public final class LoginView {

    private record DemoAccount(Role role, String username, String password, String person) {
    }

    private static final List<DemoAccount> DEMO_ACCOUNTS = List.of(
            new DemoAccount(Role.ADMINISTRATOR, "admin", "admin123", "Amira Hassan"),
            new DemoAccount(Role.RECEPTIONIST, "reception", "reception123", "Nada Saleh"),
            new DemoAccount(Role.DOCTOR, "dr.sara", "doctor123", "Dr. Sara Khalil"),
            new DemoAccount(Role.PHARMACIST, "pharmacist", "pharma123", "Mostafa Ali"),
            new DemoAccount(Role.ACCOUNTANT, "accountant", "account123", "Heba Fathy"));

    private final AppContext app;
    private final Consumer<User> onLogin;
    private final HBox root = new HBox();
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final VBox error = new VBox();

    public LoginView(AppContext app, List<String> warnings, Consumer<User> onLogin) {
        this.app = app;
        this.onLogin = onLogin;
        root.getStyleClass().add("login-root");
        VBox hero = buildHero();
        hero.prefWidthProperty().bind(root.widthProperty().multiply(0.46));
        StackPane right = new StackPane(buildLoginCard(warnings));
        right.setAlignment(Pos.CENTER);
        HBox.setHgrow(right, Priority.ALWAYS);
        root.getChildren().addAll(hero, right);
    }

    public Parent root() {
        return root;
    }

    private VBox buildHero() {
        StackPane mark = new StackPane(Icons.of(Feather.PLUS, 15, "icon-dark"));
        mark.getStyleClass().add("brand-mark");
        HBox brand = Ui.hbox(10, mark, Ui.label("CareFlow", "brand-name"));

        VBox features = Ui.vbox(18,
                feature(Feather.CLOCK, "Live patient queue", "Tokens, priorities and wait times update the moment anything changes."),
                feature(Feather.ACTIVITY, "Clinical records in one place", "Vitals, diagnoses, tests and prescriptions attached to every visit."),
                feature(Feather.CREDIT_CARD, "Pharmacy and billing in sync", "Dispensing updates stock and invoices automatically."));

        VBox hero = Ui.vbox(22, brand, Ui.spacer(),
                Ui.wrapping("Hospital operations,\nbeautifully in flow.", "hero-title"),
                Ui.wrapping("CareFlow brings reception, doctors, pharmacy and finance onto one calm, real-time workspace.", "hero-text"),
                features, Ui.spacer(),
                Ui.label("\u00A9 2026 CareFlow  \u00B7  Smart Hospital Management System", "text-muted", "text-small"));
        hero.getStyleClass().add("login-hero");
        hero.setMinWidth(420);
        return hero;
    }

    private HBox feature(Ikon icon, String title, String text) {
        StackPane box = new StackPane(Icons.of(icon, 16, "icon"));
        box.getStyleClass().add("row-icon");
        HBox row = Ui.hbox(12, box, Ui.vbox(2, Ui.label(title, "text-semibold"), Ui.wrapping(text, "text-secondary", "text-small")));
        row.getStyleClass().add("feature-row");
        row.setMaxWidth(460);
        return row;
    }

    private VBox buildLoginCard(List<String> warnings) {
        username.setPromptText("Username");
        password.setPromptText("Password");
        password.setOnAction(e -> signIn());
        username.setOnAction(e -> password.requestFocus());

        error.setManaged(false);
        error.setVisible(false);

        Button signIn = Ui.primary("Sign in", Feather.ARROW_RIGHT);
        signIn.getStyleClass().addAll("btn-block", "btn-lg");
        signIn.setContentDisplay(ContentDisplay.RIGHT);
        signIn.setOnAction(e -> signIn());

        VBox demo = Ui.vbox(6);
        for (DemoAccount account : DEMO_ACCOUNTS) {
            HBox row = Ui.hbox(10, StatusBadge.of(account.role()),
                    Ui.label(account.username(), "text-medium"), Ui.spacer(),
                    Ui.label(account.password(), "text-muted", "text-small", "text-mono"));
            row.getStyleClass().add("demo-account");
            Ui.tooltip(row, "Sign in as " + account.person());
            row.setOnMouseClicked(e -> {
                username.setText(account.username());
                password.setText(account.password());
                signIn();
            });
            demo.getChildren().add(row);
        }

        VBox card = Ui.vbox(16,
                Ui.vbox(4, Ui.label("Sign in", "modal-title"), Ui.label("Use your staff account to continue.", "page-subtitle")),
                error,
                Forms.field("Username", username),
                Forms.field("Password", password),
                signIn,
                Ui.hbox(10, Ui.grow(Ui.divider()), Ui.label("Demo accounts", "text-muted", "text-small"), Ui.grow(Ui.divider())),
                demo);
        card.getStyleClass().add("login-card");
        card.setMaxWidth(400);
        card.setPrefWidth(400);

        VBox column = Ui.vbox(14);
        column.setAlignment(Pos.CENTER);
        column.setMaxWidth(400);
        for (String warning : warnings) {
            column.getChildren().add(new AlertBanner(Tone.AMBER, Feather.ALERT_TRIANGLE, "Data warning", warning));
        }
        column.getChildren().add(card);
        return column;
    }

    private void signIn() {
        Result<User> result = app.auth().login(username.getText(), password.getText());
        if (result.isFailure()) {
            HBox box = Ui.hbox(10, Icons.of(Feather.ALERT_CIRCLE, 15, "icon-rose"), Ui.wrapping(result.error()));
            box.getStyleClass().add("form-error");
            error.getChildren().setAll(box);
            error.setManaged(true);
            error.setVisible(true);
            password.clear();
            return;
        }
        onLogin.accept(result.value());
    }
}
