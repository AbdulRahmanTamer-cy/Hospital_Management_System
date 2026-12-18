package com.careflow.ui;

import com.careflow.AppContext;
import com.careflow.common.Result;
import com.careflow.enums.Permission;
import com.careflow.exception.AccessDeniedException;
import com.careflow.exception.StorageException;
import com.careflow.model.DoctorUser;
import com.careflow.model.User;
import com.careflow.ui.components.ModalDialog;
import com.careflow.ui.components.Overlay;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Everything a view needs: the application services, the overlay and navigation. */
public record ViewContext(AppContext app, Overlay overlay, Navigator navigator) {

    public User user() {
        return app.auth().currentUser().orElseThrow();
    }

    public boolean can(Permission permission) {
        return app.auth().can(permission);
    }

    /** The doctor profile id when a doctor is signed in. */
    public Optional<String> doctorId() {
        return user() instanceof DoctorUser doctor ? Optional.ofNullable(doctor.getDoctorId()) : Optional.empty();
    }

    public LocalDate today() {
        return LocalDate.now(app.clock());
    }

    public LocalDateTime now() {
        return LocalDateTime.now(app.clock());
    }

    public void open(ModalDialog dialog) {
        overlay.open(dialog);
    }

    /**
     * Runs a user action and reports exceptional failures as toasts instead of letting them
     * crash the screen.
     */
    public <T> Optional<T> attempt(Supplier<T> action) {
        try {
            return Optional.ofNullable(action.get());
        } catch (AccessDeniedException e) {
            overlay.error("Not allowed", e.getMessage());
        } catch (StorageException e) {
            overlay.error("Could not save", e.getMessage() + ". Check that the data folder is writable.");
        } catch (RuntimeException e) {
            e.printStackTrace();
            overlay.error("Something went wrong", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        return Optional.empty();
    }

    /**
     * Runs an operation from a dialog: failures are shown inside the dialog, success closes it,
     * shows a toast and calls {@code onSuccess}.
     */
    public <T> void submit(ModalDialog dialog, Supplier<Result<T>> operation, String successTitle,
                           Function<T, String> successMessage, Consumer<T> onSuccess) {
        attempt(operation).ifPresent(result -> {
            if (result.isFailure()) {
                dialog.showError(result.error());
                return;
            }
            dialog.close();
            overlay.success(successTitle, successMessage.apply(result.value()));
            onSuccess.accept(result.value());
        });
    }

    /** Runs an operation outside a dialog and reports its outcome as a toast. */
    public <T> Optional<T> perform(Supplier<Result<T>> operation, String successTitle,
                                   Function<T, String> successMessage) {
        Optional<Result<T>> result = attempt(operation);
        if (result.isEmpty()) {
            return Optional.empty();
        }
        if (result.get().isFailure()) {
            overlay.error("Action not completed", result.get().error());
            return Optional.empty();
        }
        overlay.success(successTitle, successMessage.apply(result.get().value()));
        return Optional.ofNullable(result.get().value());
    }
}
