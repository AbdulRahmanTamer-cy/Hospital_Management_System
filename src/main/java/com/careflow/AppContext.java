package com.careflow;

import com.careflow.patterns.facade.HospitalFacade;
import com.careflow.patterns.observer.EventBus;
import com.careflow.repository.DataStore;
import com.careflow.repository.TransactionManager;
import com.careflow.service.ActivityLog;
import com.careflow.service.AppointmentService;
import com.careflow.service.AuthService;
import com.careflow.service.BillingService;
import com.careflow.service.ConsultationService;
import com.careflow.service.DepartmentService;
import com.careflow.service.DoctorService;
import com.careflow.service.PasswordHasher;
import com.careflow.service.PatientService;
import com.careflow.service.PharmacyService;
import com.careflow.service.QueueService;
import com.careflow.service.ReportService;
import com.careflow.service.SettingsService;
import com.careflow.service.UserService;

import java.time.Clock;

/**
 * Composition root: the one place where concrete repositories and services are created and
 * connected. Everything else receives its dependencies through constructors (Dependency
 * Inversion), which is also what makes the services easy to test with in-memory data.
 */
public final class AppContext {

    private final Clock clock;
    private final DataStore data;
    private final EventBus events = new EventBus();
    private final AuthService auth;
    private final ActivityLog activity;
    private final SettingsService settings;
    private final UserService users;
    private final PatientService patients;
    private final DepartmentService departments;
    private final DoctorService doctors;
    private final AppointmentService appointments;
    private final QueueService queue;
    private final ConsultationService consultations;
    private final PharmacyService pharmacy;
    private final BillingService billing;
    private final ReportService reports;
    private final HospitalFacade hospital;

    public AppContext(DataStore data, Clock clock) {
        this.clock = clock;
        this.data = data;
        PasswordHasher hasher = new PasswordHasher();
        TransactionManager transactions = data.transactions();

        auth = new AuthService(data.users, hasher);
        activity = new ActivityLog(data.activity, events, clock, auth);
        settings = new SettingsService(data.settings, auth, events, activity);
        users = new UserService(data.users, data.doctors, hasher, auth, activity, events);
        patients = new PatientService(data.patients, auth, activity, events, clock);
        departments = new DepartmentService(data.departments, auth, activity, events);
        doctors = new DoctorService(data.doctors, data.departments, auth, activity, events);
        appointments = new AppointmentService(data.appointments, data.patients, data.doctors, data.departments,
                auth, activity, events, clock);
        queue = new QueueService(data.queueTokens, auth, events, clock,
                settings::queueStrategy, () -> settings.current().getMaxMissedCalls());
        consultations = new ConsultationService(data.consultations, data.prescriptions, data.patients,
                data.medications, auth, events, clock);
        pharmacy = new PharmacyService(data.medications, data.prescriptions, data.dispenseRecords, auth, activity,
                events, clock);
        billing = new BillingService(data.invoices, data.patients, auth, activity, events, clock);
        reports = new ReportService(data.patients, data.doctors, data.departments, data.appointments,
                data.queueTokens, data.consultations, data.prescriptions, data.medications, data.dispenseRecords,
                data.invoices, clock);
        hospital = new HospitalFacade(patients, doctors, appointments, queue, consultations, pharmacy, billing,
                activity, transactions);
    }

    public Clock clock() {
        return clock;
    }

    public DataStore data() {
        return data;
    }

    public EventBus events() {
        return events;
    }

    public AuthService auth() {
        return auth;
    }

    public ActivityLog activity() {
        return activity;
    }

    public SettingsService settings() {
        return settings;
    }

    public UserService users() {
        return users;
    }

    public PatientService patients() {
        return patients;
    }

    public DepartmentService departments() {
        return departments;
    }

    public DoctorService doctors() {
        return doctors;
    }

    public AppointmentService appointments() {
        return appointments;
    }

    public QueueService queue() {
        return queue;
    }

    public ConsultationService consultations() {
        return consultations;
    }

    public PharmacyService pharmacy() {
        return pharmacy;
    }

    public BillingService billing() {
        return billing;
    }

    public ReportService reports() {
        return reports;
    }

    public HospitalFacade hospital() {
        return hospital;
    }
}
