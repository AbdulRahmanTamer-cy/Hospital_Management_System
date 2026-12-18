package com.careflow.ui;

import com.careflow.AppContext;
import com.careflow.enums.Permission;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.Role;
import com.careflow.model.ActivityEntry;
import com.careflow.model.Patient;
import com.careflow.model.User;
import com.careflow.patterns.observer.EventBus;
import com.careflow.patterns.observer.EventTopic;
import com.careflow.ui.components.Avatar;
import com.careflow.ui.components.Icons;
import com.careflow.ui.components.Overlay;
import com.careflow.ui.components.SearchInput;
import com.careflow.ui.components.SidebarNav;
import com.careflow.ui.views.PatientFileDialog;
import com.careflow.ui.views.UsersView;
import com.careflow.ui.views.View;
import com.careflow.ui.views.Views;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.kordamp.ikonli.feather.Feather;

import java.util.ArrayList;
import java.util.List;

/**
 * Main layout after sign-in: sidebar on the left, top bar with breadcrumb and global search, and
 * the current page in a scrollable content area. Implements {@link Navigator} for the views.
 */
public final class AppShell implements Navigator {

    private final AppContext app;
    private final Runnable onSignOut;
    private final StackPane root = new StackPane();
    private final BorderPane frame = new BorderPane();
    private final Overlay overlay;
    private final ViewContext ctx;
    private final SidebarNav nav;
    private final ScrollPane content = new ScrollPane();
    private final Label crumb = Ui.label("", "breadcrumb-current");
    private final SearchInput search = new SearchInput("Search patient, ID, phone...", 320).withHint("Ctrl K");
    private final ContextMenu searchResults = new ContextMenu();
    private final List<EventBus.Subscription> subscriptions = new ArrayList<>();
    private View currentView;

    public AppShell(AppContext app, Runnable onSignOut) {
        this.app = app;
        this.onSignOut = onSignOut;
        root.getChildren().add(frame);
        overlay = new Overlay(root, frame);
        ctx = new ViewContext(app, overlay, this);

        User user = ctx.user();
        nav = new SidebarNav(Page.visibleTo(user), this::go);
        frame.setLeft(buildSidebar(user));

        content.setFitToWidth(true);
        content.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        content.getStyleClass().add("app-content");
        VBox center = new VBox(buildTopBar(), content);
        VBox.setVgrow(content, Priority.ALWAYS);
        center.getStyleClass().add("app-content");
        frame.setCenter(center);

        subscriptions.add(FxEvents.subscribe(app.events(), e -> updateBadges(), EventTopic.QUEUE, EventTopic.PHARMACY));
        subscriptions.add(FxEvents.subscribe(app.events(), e -> {
            if (ctx.can(Permission.VIEW_INVENTORY) && !e.message().endsWith("restocked")) {
                overlay.toast(Overlay.ToastKind.WARNING, "Stock alert", e.message());
            }
        }, EventTopic.STOCK_ALERT));
        updateBadges();
        go(Page.OVERVIEW);
    }

    public Parent root() {
        return root;
    }

    /** The context handed to views; exposed for developer tooling. */
    ViewContext context() {
        return ctx;
    }

    public Overlay overlay() {
        return overlay;
    }

    // ------------------------------------------------------------ navigation

    @Override
    public void go(Page page) {
        if (!ctx.can(page.permission())) {
            overlay.error("Not available", "Your role cannot open " + page.label() + ".");
            return;
        }
        if (currentView != null) {
            currentView.dispose();
        }
        currentView = Views.create(page, ctx);
        Node node = ctx.attempt(currentView::build).orElseGet(() -> Ui.label("This page could not be loaded."));
        content.setContent(node);
        content.setVvalue(0);
        crumb.setText(page.label());
        nav.setActive(page);
    }

    @Override
    public void openPatient(String patientId) {
        PatientFileDialog.open(ctx, patientId);
    }

    /** The node of the current page (used by the screenshot tool to capture full pages). */
    Node pageNode() {
        return content.getContent();
    }

    public void focusSearch() {
        search.field().requestFocus();
    }

    private void signOut() {
        if (currentView != null) {
            currentView.dispose();
        }
        subscriptions.forEach(EventBus.Subscription::close);
        app.auth().logout();
        onSignOut.run();
    }

    // ------------------------------------------------------------ sidebar

    private VBox buildSidebar(User user) {
        StackPane mark = new StackPane(Icons.of(Feather.PLUS, 15, "icon-dark"));
        mark.getStyleClass().add("brand-mark");
        HBox brand = Ui.hbox(10, mark, Ui.label("CareFlow", "brand-name"), Ui.spacer(), Ui.label("Dashboard", "text-muted", "text-small"));
        brand.getStyleClass().add("brand");

        StackPane orgMark = new StackPane(Icons.of(Feather.HEART, 14, "icon-rose"));
        orgMark.getStyleClass().add("org-mark");
        HBox org = Ui.hbox(10, orgMark, Ui.vbox(1,
                Ui.label(app.settings().current().getHospitalName(), "org-name"),
                Ui.label(user.getRole().label(), "org-role")));
        org.getStyleClass().add("org-card");

        VBox top = Ui.vbox(10, brand, org);
        Button cta = callToAction(user);
        if (cta != null) {
            top.getChildren().add(cta);
        }

        ScrollPane navScroll = new ScrollPane(nav);
        navScroll.setFitToWidth(true);
        navScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(navScroll, Priority.ALWAYS);

        Button signOut = Ui.iconButton(Feather.LOG_OUT, "Sign out");
        signOut.setOnAction(e -> signOut());
        HBox footer = Ui.hbox(10, new Avatar(user.getFullName(), 32),
                Ui.grow(Ui.vbox(1, Ui.label(user.getFullName(), "user-name"), Ui.label("@" + user.getUsername(), "user-role"))),
                signOut);
        footer.getStyleClass().add("sidebar-footer");

        VBox sidebar = new VBox(top, navScroll, footer);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setMinWidth(240);
        sidebar.setPrefWidth(240);
        sidebar.setMaxWidth(240);
        return sidebar;
    }

    /** The white primary button under the brand; its action depends on the role. */
    private Button callToAction(User user) {
        Button button;
        if (user.getRole() == Role.RECEPTIONIST) {
            button = Ui.primary("Quick check-in", Feather.USER_CHECK);
            button.setOnAction(e -> Views.quickCheckIn(ctx));
        } else if (user.getRole() == Role.DOCTOR) {
            button = Ui.primary("Call next patient", Feather.BELL);
            button.setOnAction(e -> {
                go(Page.CONSULTATION);
                Views.callNextPatient(ctx);
            });
        } else if (user.getRole() == Role.PHARMACIST) {
            button = Ui.primary("Dispense medication", Feather.PACKAGE);
            button.setOnAction(e -> go(Page.PHARMACY));
        } else if (user.getRole() == Role.ACCOUNTANT) {
            button = Ui.primary("Record a payment", Feather.CREDIT_CARD);
            button.setOnAction(e -> go(Page.BILLING));
        } else {
            button = Ui.primary("Add staff account", Feather.USER_PLUS);
            button.setOnAction(e -> {
                go(Page.USERS);
                UsersView.openCreate(ctx);
            });
        }
        button.getStyleClass().add("cta-button");
        return button;
    }

    private void updateBadges() {
        if (app.auth().currentUser().isEmpty()) {
            return;
        }
        String doctorId = ctx.doctorId().orElse(null);
        int waiting = app.queue().waiting(doctorId).size();
        boolean urgent = app.queue().waiting(doctorId).stream()
                .anyMatch(t -> t.getPriority() == QueuePriority.URGENT);
        nav.setBadge(Page.QUEUE, waiting, urgent);
        nav.setBadge(Page.PHARMACY, ctx.can(Permission.DISPENSE_MEDICATION) ? app.pharmacy().pending().size() : 0, false);
    }

    // ------------------------------------------------------------ top bar

    private HBox buildTopBar() {
        HBox breadcrumb = Ui.hbox(8, Ui.label("CareFlow", "breadcrumb"), Icons.of(Feather.CHEVRON_RIGHT, 14, "breadcrumb-sep"), crumb);

        search.onChange(this::showSearchResults);
        search.field().setOnAction(e -> {
            List<Patient> matches = app.patients().search(search.text());
            if (!matches.isEmpty()) {
                openFromSearch(matches.get(0));
            }
        });

        Button bell = Ui.iconButton(Feather.BELL, "Recent activity");
        bell.setOnAction(e -> showActivityMenu(bell));

        HBox bar = Ui.hbox(10, breadcrumb, Ui.spacer(), search, bell);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    private void showSearchResults(String text) {
        searchResults.hide();
        if (text == null || text.trim().length() < 2) {
            return;
        }
        List<Patient> matches = app.patients().search(text).stream().limit(7).toList();
        searchResults.getItems().clear();
        if (matches.isEmpty()) {
            CustomMenuItem none = new CustomMenuItem(Ui.label("No patients match \"" + text.trim() + "\"", "text-muted"), false);
            searchResults.getItems().add(none);
        }
        for (Patient patient : matches) {
            HBox row = Ui.hbox(10, new Avatar(patient.getFullName(), 26),
                    Ui.twoLine(patient.getFullName(), patient.getId() + "  ·  " + patient.getPhone()));
            row.setPrefWidth(300);
            CustomMenuItem item = new CustomMenuItem(row, true);
            item.setOnAction(e -> openFromSearch(patient));
            searchResults.getItems().add(item);
        }
        searchResults.show(search, Side.BOTTOM, 0, 6);
    }

    private void openFromSearch(Patient patient) {
        searchResults.hide();
        search.field().clear();
        openPatient(patient.getId());
    }

    private void showActivityMenu(Node anchor) {
        ContextMenu menu = new ContextMenu();
        menu.getItems().add(new CustomMenuItem(Ui.label("Recent activity", "card-title"), false));
        menu.getItems().add(new SeparatorMenuItem());
        for (ActivityEntry entry : app.activity().recent(7)) {
            VBox row = Ui.vbox(2, Ui.wrapping(entry.message(), "text-small"),
                    Ui.label(Formats.ago(entry.timestamp(), ctx.now()) + "  ·  " + entry.actor(), "text-xs", "text-muted"));
            row.setPrefWidth(320);
            row.setMaxWidth(320);
            menu.getItems().add(new CustomMenuItem(row, false));
        }
        menu.show(anchor, Side.BOTTOM, -280, 6);
    }

    /** Shows start-up problems (corrupted files, read-only folder) once the user is in. */
    public void showWarnings(List<String> warnings) {
        warnings.forEach(w -> overlay.toast(Overlay.ToastKind.WARNING, "Data warning", w));
    }
}
