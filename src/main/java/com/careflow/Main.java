package com.careflow;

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
        System.out.println("CareFlow is starting...");
    }
}
