package com.careflow.ui;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Developer tool (not a test): signs in, opens pages and saves PNG screenshots, so UI changes can
 * be reviewed without clicking through the app.
 *
 * <pre>
 * java -Dcareflow.data=/tmp/cf ScreenshotTool &lt;username&gt; &lt;password&gt; &lt;outDir&gt; OVERVIEW QUEUE ...
 * </pre>
 * Use {@code login} as a page name to capture the sign-in screen and {@code patient:P-1001} to
 * capture a patient file, {@code book:P-1001} for the booking dialog. {@code do:call} and
 * {@code do:start} call and start the signed-in doctor's next patient.
 */
public final class ScreenshotTool {

    public static void main(String[] args) {
        Application.launch(Runner.class, args);
    }

    public static final class Runner extends Application {

        @Override
        public void start(Stage stage) {
            var args = getParameters().getRaw();
            String user = args.get(0);
            String password = args.get(1);
            File out = new File(args.get(2));
            out.mkdirs();
            Deque<String> pages = new ArrayDeque<>(args.subList(3, args.size()));

            CareFlowApp app = new CareFlowApp();
            app.start(stage);
            if (pages.peek() != null && pages.peek().equals("login")) {
                pages.poll();
                later(1200, () -> {
                    save(app.scene().snapshot(null), new File(out, "login.png"));
                    app.enterAs(user, password);
                    next(app, pages, out);
                });
                return;
            }
            app.enterAs(user, password);
            next(app, pages, out);
        }

        private void next(CareFlowApp app, Deque<String> pages, File out) {
            String page = pages.poll();
            if (page == null) {
                later(400, Platform::exit);
                return;
            }
            boolean full = page.endsWith("+full");
            String name = full ? page.substring(0, page.length() - 5) : page;
            if (name.startsWith("patient:")) {
                app.shell().openPatient(name.substring("patient:".length()));
            } else if (name.equals("do:call")) {
                com.careflow.ui.views.Views.callNextPatient(app.shell().context());
            } else if (name.equals("do:start")) {
                var ctx = app.shell().context();
                ctx.app().queue().active(ctx.doctorId().orElseThrow()).stream()
                        .filter(t -> t.getStatus() == com.careflow.enums.QueueStatus.CALLED).findFirst()
                        .ifPresent(t -> ctx.app().hospital().startConsultation(t.getId()));
            } else if (name.equals("dispense")) {
                var ctx = app.shell().context();
                ctx.app().pharmacy().pending().stream().findFirst()
                        .ifPresent(p -> com.careflow.ui.views.DispenseDialog.open(ctx, p));
            } else if (name.equals("invoice")) {
                var ctx = app.shell().context();
                ctx.app().billing().all().stream().filter(i -> !i.getPayments().isEmpty()
                                && i.getState() != com.careflow.enums.InvoiceState.PAID).findFirst()
                        .ifPresent(i -> com.careflow.ui.views.InvoiceDialogs.open(ctx, i));
            } else if (name.equals("doctorform")) {
                var ctx = app.shell().context();
                com.careflow.ui.views.DoctorFormDialog.open(ctx, ctx.app().doctors().all().get(0));
            } else if (name.equals("reschedule")) {
                var ctx = app.shell().context();
                ctx.app().appointments().between(ctx.today().plusDays(1), ctx.today().plusDays(7)).stream()
                        .findFirst()
                        .ifPresent(a -> com.careflow.ui.views.BookingDialog.reschedule(ctx, a));
            } else if (name.startsWith("book:")) {
                com.careflow.ui.views.BookingDialog.book(app.shell().context(), name.substring("book:".length()));
            } else {
                app.shell().go(Page.valueOf(name));
            }
            later(1300, () -> {
                File file = new File(out, page.toLowerCase().replace(':', '-').replace('+', '-') + ".png");
                save(full ? app.shell().pageNode().snapshot(null, null) : app.scene().snapshot(null), file);
                next(app, pages, out);
            });
        }

        private static void later(int millis, Runnable action) {
            PauseTransition pause = new PauseTransition(Duration.millis(millis));
            pause.setOnFinished(e -> action.run());
            pause.play();
        }

        private static void save(WritableImage image, File file) {
            int w = (int) image.getWidth();
            int h = (int) image.getHeight();
            BufferedImage buffered = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            PixelReader reader = image.getPixelReader();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    buffered.setRGB(x, y, reader.getArgb(x, y));
                }
            }
            try {
                ImageIO.write(buffered, "png", file);
                System.out.println("saved " + file);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
