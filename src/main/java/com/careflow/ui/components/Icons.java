package com.careflow.ui.components;

import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

/** Crisp vector icons (Feather set via Ikonli). Never use emoji for icons. */
public final class Icons {

    private Icons() {
    }

    public static FontIcon of(Ikon icon) {
        return of(icon, 16);
    }

    public static FontIcon of(Ikon icon, int size, String... styleClasses) {
        FontIcon fontIcon = new FontIcon(icon);
        fontIcon.setIconSize(size);
        fontIcon.getStyleClass().add("icon");
        fontIcon.getStyleClass().addAll(styleClasses);
        return fontIcon;
    }
}
