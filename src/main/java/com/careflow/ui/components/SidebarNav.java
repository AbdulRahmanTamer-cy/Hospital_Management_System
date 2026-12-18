package com.careflow.ui.components;

import com.careflow.ui.Page;
import com.careflow.ui.Ui;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Grouped navigation list with an active "pill" and optional count badges. */
public final class SidebarNav extends VBox {

    private final Map<Page, HBox> items = new EnumMap<>(Page.class);
    private final Map<Page, Label> badges = new EnumMap<>(Page.class);

    public SidebarNav(List<Page> pages, Consumer<Page> onSelect) {
        setSpacing(2);
        Page.Section current = null;
        for (Page page : pages) {
            if (page.section() != current) {
                current = page.section();
                getChildren().add(Ui.label(current.label(), "nav-section-label"));
            }
            Label badge = Ui.label("", "nav-badge");
            badge.setVisible(false);
            badge.setManaged(false);
            HBox item = Ui.hbox(10, Icons.of(page.icon(), 16), Ui.label(page.label(), "nav-label"), Ui.spacer(), badge);
            item.getStyleClass().add("nav-item");
            item.setOnMouseClicked(e -> onSelect.accept(page));
            items.put(page, item);
            badges.put(page, badge);
            getChildren().add(item);
        }
    }

    public void setActive(Page page) {
        items.forEach((p, item) -> {
            item.getStyleClass().remove("active");
            if (p == page) {
                item.getStyleClass().add("active");
            }
        });
    }

    /** Shows {@code count} next to the page, or hides the badge when it is zero. */
    public void setBadge(Page page, int count, boolean urgent) {
        Label badge = badges.get(page);
        if (badge == null) {
            return;
        }
        badge.setText(String.valueOf(count));
        badge.getStyleClass().remove("rose");
        if (urgent) {
            badge.getStyleClass().add("rose");
        }
        badge.setVisible(count > 0);
        badge.setManaged(count > 0);
    }
}
