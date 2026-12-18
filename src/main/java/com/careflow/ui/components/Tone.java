package com.careflow.ui.components;

/** Semantic colours of the design system; each maps to a CSS modifier class. */
public enum Tone {
    BLUE("blue"),
    EMERALD("emerald"),
    AMBER("amber"),
    ROSE("rose"),
    VIOLET("violet"),
    NEUTRAL("neutral");

    private final String cssClass;

    Tone(String cssClass) {
        this.cssClass = cssClass;
    }

    public String css() {
        return cssClass;
    }

    public String iconClass() {
        return this == NEUTRAL ? "icon-muted" : "icon-" + cssClass;
    }
}
