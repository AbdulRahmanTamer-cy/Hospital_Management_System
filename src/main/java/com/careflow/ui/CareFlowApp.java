package com.careflow.ui;

import com.careflow.AppContext;
import com.careflow.exception.StorageException;
import com.careflow.repository.DataStore;
import com.careflow.service.DemoDataSeeder;
import com.careflow.service.QueueSync;
import com.careflow.ui.views.LoginView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.io.InputStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * JavaFX application: loads fonts and data, then switches between the login screen and the
 * application shell.
 */
public final class CareFlowApp extends Application {

    /** Override with {@code -Dcareflow.data=<folder>} to keep data somewhere else. */
    public static final String DATA_FOLDER_PROPERTY = "careflow.data";

    private static final String[] FONTS = {"Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold"};

    private Stage stage;
    private Scene scene;
    private AppContext app;
    private final List<String> warnings = new ArrayList<>();
    private AppShell shell;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        loadFonts();
        app = createContext();

        scene = new Scene(new StackPane(), 1440, 900);
        scene.setFill(Color.web("#09090b"));
        scene.getStylesheets().add(getClass().getResource("/css/theme.css").toExternalForm());
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN), () -> {
            if (shell != null) {
                shell.focusSearch();
            }
        });

        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            error.printStackTrace();
            if (shell != null) {
                Platform.runLater(() -> shell.overlay().error("Unexpected error", String.valueOf(error.getMessage())));
            }
        });

        showLogin();
        stage.setTitle("CareFlow - Smart Hospital Management");
        stage.setMinWidth(1180);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.show();
    }

    private AppContext createContext() {
        Path folder = Path.of(System.getProperty(DATA_FOLDER_PROPERTY,
                Path.of(System.getProperty("user.home"), ".careflow", "data").toString()));
        DataStore store;
        try {
            store = DataStore.openFolder(folder);
        } catch (StorageException e) {
            store = DataStore.inMemory();
            warnings.add(e.getMessage() + ". CareFlow is running in temporary mode and changes will not be saved.");
        }
        warnings.addAll(store.warnings());
        Clock clock = Clock.systemDefaultZone();
        try {
            DemoDataSeeder.seedIfEmpty(store, clock);
        } catch (StorageException e) {
            warnings.add("Demo data could not be saved: " + e.getMessage());
        }
        try {
            int repaired = QueueSync.repair(store.appointments, store.queueTokens, clock);
            if (repaired > 0) {
                System.out.println("CareFlow: repaired " + repaired + " queue record(s) that were out of sync with their appointments.");
            }
        } catch (StorageException e) {
            warnings.add("The waiting queue could not be checked against today's appointments: " + e.getMessage());
        }
        return new AppContext(store, clock);
    }

    private void showLogin() {
        shell = null;
        setRoot(new LoginView(app, warnings, user -> showShell()).root());
    }

    private void showShell() {
        shell = new AppShell(app, this::showLogin);
        setRoot(shell.root());
        shell.showWarnings(warnings);
        warnings.clear();
    }

    private void setRoot(Parent root) {
        scene.setRoot(root);
    }

    private void loadFonts() {
        for (String font : FONTS) {
            try (InputStream in = getClass().getResourceAsStream("/fonts/" + font + ".ttf")) {
                if (in != null) {
                    Font.loadFont(in, 13);
                }
            } catch (Exception e) {
                System.err.println("Could not load font " + font + ": " + e.getMessage());
            }
        }
    }

    /** Signs in without the login form. Used by the screenshot tool in the test sources. */
    boolean enterAs(String username, String password) {
        if (app.auth().login(username, password).isFailure()) {
            return false;
        }
        showShell();
        return true;
    }

    AppShell shell() {
        return shell;
    }

    Scene scene() {
        return scene;
    }
}
