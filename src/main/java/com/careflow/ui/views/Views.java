package com.careflow.ui.views;

import com.careflow.model.Patient;
import com.careflow.ui.Page;
import com.careflow.ui.Ui;
import com.careflow.ui.ViewContext;
import com.careflow.ui.components.EmptyState;
import javafx.scene.Node;
import org.kordamp.ikonli.feather.Feather;

import java.util.Optional;

/** Creates the view for each page, and exposes shortcuts used by the sidebar call-to-action. */
public final class Views {

    private Views() {
    }

    public static View create(Page page, ViewContext ctx) {
        return switch (page) {
            case OVERVIEW -> new DashboardView(ctx);
            case PATIENTS -> new PatientsView(ctx);
            case APPOINTMENTS -> new AppointmentsView(ctx);
            case QUEUE -> new QueueView(ctx);
            case CONSULTATION -> new ConsultationView(ctx);
            case PHARMACY -> new PharmacyView(ctx);
            case BILLING -> new BillingView(ctx);
            case REPORTS -> new ReportsView(ctx);
            case DOCTORS -> new DoctorsView(ctx);
            default -> new PlaceholderView(ctx, page);
        };
    }

    /** Receptionist shortcut: opens the check-in dialog from anywhere. */
    public static void quickCheckIn(ViewContext ctx) {
        CheckInDialog.open(ctx, null);
    }

    /** Doctor shortcut: calls the next patient in their queue. */
    public static void callNextPatient(ViewContext ctx) {
        Optional<String> doctorId = ctx.doctorId();
        if (doctorId.isEmpty()) {
            ctx.overlay().error("Not available", "Only doctors can call patients from their queue.");
            return;
        }
        ctx.perform(() -> ctx.app().hospital().callNextPatient(doctorId.get()), "Patient called",
                token -> token.getTokenNumber() + " - " + ctx.app().patients().find(token.getPatientId())
                        .map(Patient::getFullName).orElse(token.getPatientId()) + ", please come in");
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
