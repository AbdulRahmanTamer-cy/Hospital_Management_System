# CareFlow: Smart Hospital Management System

CareFlow is a desktop app for running a small hospital. It covers patient registration, appointments, the waiting-room queue, consultations, the pharmacy, billing and management reports. It is written in Java 21 with JavaFX (plain Java and CSS, no FXML), and it stores its data in JSON files.

## Running it

You need **JDK 21 or newer**. Maven does not need to be installed, because the project includes the Maven Wrapper.

```bash
./mvnw javafx:run          # macOS / Linux / Git Bash
mvnw.cmd javafx:run        # Windows cmd / PowerShell
./mvnw test                # run the JUnit 5 test suite
```

**VS Code:** open the folder with the *Extension Pack for Java* installed, then run **CareFlow** from *Run and Debug* (`.vscode/launch.json`) or run `com.careflow.Main`.

On first launch, CareFlow fills an empty data folder with realistic demo data:

- 7 departments and 11 doctors
- 44 patients
- two weeks of visit history
- a live queue for today
- prescriptions waiting at the pharmacy
- low-stock medication and partly paid invoices

### Demo accounts

| Role          | Username      | Password       |
|---------------|---------------|----------------|
| Administrator | `admin`       | `admin123`     |
| Receptionist  | `reception`   | `reception123` |
| Doctor        | `dr.sara`     | `doctor123`    |
| Pharmacist    | `pharmacist`  | `pharma123`    |
| Accountant    | `accountant`  | `account123`   |

Every doctor can sign in as `dr.<first name>` with password `doctor123`, for example `dr.karim`. Dr. Tarek's account is deactivated, so it shows what a refused sign-in looks like.

### Where the data lives

Data is saved in `~/.careflow/data` (on Windows, `%USERPROFILE%\.careflow\data`), with one JSON file per kind of record. To use another folder, start the app with `-Dcareflow.data=<folder>`. To start over with fresh demo data, delete the folder. **Settings → Data storage** shows the current path.

At start-up, CareFlow checks today's appointments against the waiting queue (`QueueSync`). A checked-in or in-progress appointment with no queue token for today gets one, and a token whose appointment is already finished leaves the queue. This repairs data saved by older versions.

## What each role can do

| Role | Screens |
|---|---|
| Receptionist | Overview, Patients (register/edit), Appointments (book, reschedule, cancel, no-show), Queue (check-in, priority) |
| Doctor | Overview, Patients (read), Appointments, Queue, **Consultation** (call next, start, not responding, record visit), Pharmacy (read stock) |
| Pharmacist | Overview, Patients (read), **Pharmacy** (dispense fully/partially, reject, inventory, restock) |
| Accountant | Overview, Patients (read), **Billing** (payments, discounts, insurance, manual invoices), Reports |
| Administrator | Overview, read access to clinical screens, Reports, Doctors & departments, Users & roles, Settings |

The services enforce these permissions as well (`AccessGuard`), so hiding a button in the UI is never the only protection.

**Shortcuts:**

- `Ctrl+K` focuses the patient search in the top bar.
- The white button at the top of the sidebar runs each role's most common action, such as *Quick check-in* or *Call next patient*.

## Architecture

```
com.careflow
├── Main, AppContext        entry point; composition root that wires everything together
├── enums, model            domain types (no JavaFX, no persistence code)
├── common                  Result<T>, Validation, Money, IdGenerator
├── repository              Repository interfaces, JSON file storage, transactions
├── service                 business rules: one service per area, no JavaFX imports
├── patterns                design-pattern implementations (see below)
├── exception               StorageException, AccessDeniedException
└── ui                      AppShell, reusable components, one View per page
    resources/css/theme.css dark design system; resources/fonts/Inter
```

- **Layers:** the UI calls services or the `HospitalFacade`, services use repositories, and repositories read and write JSON. Services never import JavaFX.
- **Business failures:** these come back as `Result<T>` values with readable messages, so exceptions are not used for ordinary validation. Only storage failures (`StorageException`) and permission violations (`AccessDeniedException`) are thrown, and the UI turns them into toasts.
- **Safe storage:** every save writes a temporary file and then atomically replaces the old one. A corrupted file is copied to `*.corrupt-<timestamp>` and reported at start-up, and the app still opens. If the data folder can't be used, the app runs in memory and shows a warning.
- **All-or-nothing operations:** operations that span several records run in a snapshot transaction, such as completing a visit (consultation, prescription, appointment, queue token and invoice) or dispensing (stock, prescription, dispense log and invoice). If any step fails, both memory and disk are restored.
- **Appointments and the queue stay in step:** every step that changes both (check in, call, start, complete, cancel, no-show) goes through `HospitalFacade`. The rules:
  - a patient can't book two overlapping appointments, or two active appointments with the same doctor on the same day
  - only a *booked* appointment can be checked in, and it gets exactly one queue token
  - a patient holds at most one active token (waiting, called or with a doctor) at a time

### Design patterns

| Pattern | Where | Role |
|---|---|---|
| Factory Method | `patterns/factory/UserFactory` | Creates the right `User` subclass for a role, both when an account is created and when users are loaded from JSON |
| Builder | `Consultation.Builder`, `Prescription.Builder`, `Invoice.Builder` | Builds complex records and checks required parts (a diagnosis, at least one prescription item) |
| State | `patterns/state/*` | `Booked → CheckedIn → InProgress → Completed`, with `Cancelled`/`NoShow`; each state decides which transitions are allowed |
| Strategy | `patterns/strategy/*` | Queue order: *Priority first*, *Arrival order*, or *Fair wait* (waiting time raises priority). Can be switched at runtime in Settings |
| Decorator | `patterns/decorator/*` | Invoice amount = line items, wrapped by `DiscountDecorator`, then `InsuranceCoverageDecorator`; each wrapper adds a line to the breakdown |
| Observer | `patterns/observer/EventBus` | Services publish events by topic; open screens, sidebar badges and stock-alert toasts update live (`FxEvents` moves the update onto the FX thread) |
| Facade | `patterns/facade/HospitalFacade` | One entry point for multi-step workflows (book, reschedule, check in, call, complete visit, cancel, no-show, dispense, adjust invoice), each run in a transaction |

There is deliberately no Singleton. `AppContext` creates exactly one instance of each service and passes it through constructors.

### SOLID in practice

- **Single responsibility:** each service owns one area. For example, `PatientValidator` only validates, `ReportCsv` only formats the export, and views only display data.
- **Open/closed:** new departments are data, not code. A new queue order is a new `QueueOrderingStrategy`, and a new invoice adjustment is a new decorator.
- **Liskov substitution:** every `User` subclass works wherever a `User` is expected, and each one differs only in its permission set.
- **Interface segregation:** `ReadOnlyRepository` is separate from `Repository`, so services that only read can't write. Services depend on `AccessGuard`, not on the whole `AuthService`.
- **Dependency inversion:** services depend on repository interfaces, a `Clock`, and a `TransactionManager`, all injected by `AppContext`. Tests replace them with in-memory storage and a movable clock.

## Tests

`./mvnw test` runs the full suite (97 tests at the time of writing). Most tests use `TestHospital`, a small hospital built through the real services with a clock the tests can move forward. The tests cover:

- **Normal workflows:** registration, booking, check-in, calling, consultation with billing, dispensing, payments, CSV export.
- **Invalid input and missing permissions:** validation messages, duplicate patients, and role violations that throw `AccessDeniedException`.
- **Boundaries:**
  - first and last slot of the working day
  - double booking, and a second same-day appointment with the same doctor
  - checking in twice, or holding two active queue tokens at once
  - seeded demo data, including seeding just after midnight: every checked-in or in-progress appointment has a matching token in today's queue
  - the missed-call limit
  - stock reaching exactly zero
  - dispensing more than is in stock or more than was prescribed
  - an exact payment that settles an invoice, and overpayment
- **Storage:** round trips, corrupted files, damaged records, transaction rollback on disk, and falling back to memory when the data folder can't be used.

`src/test/java/com/careflow/ui/ScreenshotTool.java` is a developer tool, not a test. It signs in and saves PNG screenshots of pages, so you can review UI changes without clicking through the app.
