package com.careflow.ui.views;

import com.careflow.ui.Page;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.EmptyState;
import com.careflow.ui.components.Overlay;
import javafx.scene.Node;
import org.kordamp.ikonli.feather.Feather;

/** Creates the view for each page, and exposes shortcuts used by the sidebar call-to-action. */
public final class Views {

    private Views() {
    }

    public static View create(Page page, ViewContext ctx) {
        return switch (page) {
            case OVERVIEW -> new DashboardView(ctx);
            case PATIENTS -> new PatientsView(ctx);
            case APPOINTMENTS -> new AppointmentsView(ctx);
            default -> new PlaceholderView(ctx, page);
        };
    }

    /** Receptionist shortcut: opens the check-in dialog from anywhere. */
    public static void quickCheckIn(ViewContext ctx) {
        CheckInDialog.open(ctx, null);
    }

    /** Doctor shortcut: calls the next patient in their queue. */
    public static void callNextPatient(ViewContext ctx) {
        ctx.overlay().toast(Overlay.ToastKind.INFO, "Queue", "Coming soon");
    }

    /** Temporary page used while a screen is being built. */
    private static final class PlaceholderView extends View {

        private final Page page;

        PlaceholderView(ViewContext ctx, Page page) {
            super(ctx);
            this.page = page;
        }

        @Override
        public Node build() {
            return page(Ui.pageHeader(page.label(), "This screen is being built."),
                    Ui.card(new EmptyState(Feather.TOOL, "Under construction", "Check back soon.")));
        }
    }
}
