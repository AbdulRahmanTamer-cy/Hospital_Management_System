package com.careflow;

import com.careflow.ui.CareFlowApp;
import javafx.application.Application;

/**
 * Application entry point.
 *
 * <p>Kept separate from the JavaFX {@code Application} subclass so the app can be launched
 * from a plain classpath (VS Code, {@code java -jar}) without the
 * "JavaFX runtime components are missing" error.</p>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Application.launch(CareFlowApp.class, args);
    }
}
