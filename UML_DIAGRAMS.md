# CareFlow UML Diagrams

UML model of the CareFlow Smart Hospital Management System, generated from the code in `src/main/java/com/careflow`. Each diagram is also available as a standalone Mermaid file in [`uml/`](uml/) and as a pre-rendered image in [`uml/png/`](uml/png/). To re-export a diagram after editing it, run for example `npx -p @mermaid-js/mermaid-cli mmdc -i uml/02-class-diagram.mmd -o class-diagram.svg`.

> **Notation.** Mermaid has no native use case or activity diagram, so diagrams 1 and 5 are drawn as flowcharts. Inside flowchart labels, `#lt;` / `#gt;` are Mermaid entity codes for `<` / `>`: a raw `<<include>>` would be removed by Mermaid's HTML sanitizer.

## Contents

- [1. Use Case Diagram](#1-use-case-diagram)
- [2. Core System Class Diagram](#2-core-system-class-diagram)
- [3. Sequence Diagram #1 - Appointment Booking & Validation](#3-sequence-diagram-1---appointment-booking--validation)
- [4. Sequence Diagram #2 - Consultation Completion](#4-sequence-diagram-2---consultation-completion)
- [5. Activity Diagram - End-to-End Patient Visit](#5-activity-diagram---end-to-end-patient-visit)
- [6. State Diagram #1 - Appointment Lifecycle](#6-state-diagram-1---appointment-lifecycle)
- [7. Extra #1 (Sequence Diagram #3) - Pharmacy Dispensing & Failure Rollback](#7-extra-1-sequence-diagram-3---pharmacy-dispensing--failure-rollback)
- [8. Extra #2 (State Diagram #2) - Prescription & Invoice Lifecycles](#8-extra-2-state-diagram-2---prescription--invoice-lifecycles)
- [9. Extra #3 - Layered Architecture & Design Patterns Map](#9-extra-3---layered-architecture--design-patterns-map)

## 1. Use Case Diagram

Models the five `Role` actors (`Administrator`, `Receptionist`, `Doctor`, `Pharmacist`, `Accountant`) outside the CareFlow boundary, grouped by functional area. Each association is backed by a `Permission` in the matching `User` subclass. `<<include>>` edges show behaviour the base use case always runs (credential check, `AccessGuard.require`, slot validation, stock verification, invoice issuing). `<<extend>>` edges show optional behaviour (partial dispensing, partial payment, tests and prescriptions, CSV export, no-response handling).

Source: [`uml/01-use-case.mmd`](uml/01-use-case.mmd) · PNG: [`uml/png/01-use-case.png`](uml/png/01-use-case.png)

```mermaid
%% CareFlow - UML Use Case Diagram (rendered as a Mermaid flowchart)
%% Actors map 1:1 to com.careflow.enums.Role; every association below is backed by a
%% Permission granted in the matching User subclass (AdministratorUser, ReceptionistUser, ...).
flowchart LR
    ADM["«actor»<br/>Administrator"]
    REC["«actor»<br/>Receptionist"]
    DOC["«actor»<br/>Doctor"]
    PHA["«actor»<br/>Pharmacist"]
    ACC["«actor»<br/>Accountant"]

    subgraph CareFlow["CareFlow Smart Hospital System"]
        direction TB

        subgraph ACCESS["Access Control"]
            UC_LOGIN(["Sign in<br/>(AuthService.login)"])
            UC_CRED(["Verify credentials<br/>(PasswordHasher.matches)"])
            UC_PERM(["Check role permission<br/>(AccessGuard.require)"])
        end

        subgraph PM["Patient Management"]
            UC_REG(["Register patient"])
            UC_VALP(["Validate details &<br/>detect duplicates"])
            UC_UPD(["Update patient details"])
            UC_SEARCH(["Search patients<br/>(name / ID / phone)"])
            UC_FILE(["View patient file"])
        end

        subgraph DD["Doctor / Department Management & Administration"]
            UC_DEPT(["Manage departments<br/>(add / edit / open / close)"])
            UC_DOCS(["Manage doctors &<br/>working schedules"])
            UC_USERS(["Manage user accounts<br/>(create / deactivate / reset password)"])
            UC_SET(["Configure settings<br/>(queue strategy, max missed calls)"])
        end

        subgraph AS["Appointment Scheduling"]
            UC_BOOK(["Book appointment"])
            UC_SLOT(["Validate slot<br/>(doctor active, department open,<br/>working hours, no conflict)"])
            UC_RESCH(["Reschedule appointment"])
            UC_CANCEL(["Cancel appointment"])
            UC_NOSHOW(["Mark appointment no-show"])
        end

        subgraph CQ["Check-In & Queue"]
            UC_CHECKIN(["Check in patient<br/>(with priority)"])
            UC_TOKEN(["Issue queue token"])
            UC_PRIO(["Change queue priority"])
            UC_CALL(["Call next patient"])
            UC_ORDER(["Order queue by<br/>active strategy"])
            UC_NORESP(["Mark patient<br/>not responding"])
        end

        subgraph MC["Medical Consultation"]
            UC_START(["Start consultation"])
            UC_COMPLETE(["Complete consultation<br/>(symptoms, vitals, diagnosis, notes)"])
            UC_TESTS(["Request medical tests"])
            UC_RX(["Write prescription"])
            UC_ALLERGY(["Check patient allergies"])
            UC_VISITINV(["Issue visit invoice"])
        end

        subgraph PP["Prescription & Pharmacy"]
            UC_DISP(["Dispense prescription"])
            UC_STOCK(["Verify stock availability"])
            UC_PARTIAL(["Dispense partially"])
            UC_PHINV(["Issue pharmacy invoice"])
            UC_REJECT(["Reject prescription"])
            UC_INV(["Manage medication inventory"])
            UC_RESTOCK(["Restock medication"])
        end

        subgraph BP["Billing & Payments"]
            UC_PAY(["Record payment"])
            UC_PARTPAY(["Accept partial payment"])
            UC_ADJUST(["Adjust invoice<br/>(discount / insurance)"])
            UC_MANUAL(["Create manual invoice"])
        end

        subgraph RD["Reports & Dashboard"]
            UC_DASH(["View live dashboard"])
            UC_REPORTS(["View period reports"])
            UC_CSV(["Export report CSV"])
        end
    end

    %% ---------------- actor associations (left side)
    ADM --- UC_LOGIN
    ADM --- UC_DASH
    ADM --- UC_SEARCH
    ADM --- UC_DEPT
    ADM --- UC_DOCS
    ADM --- UC_USERS
    ADM --- UC_SET
    ADM --- UC_REPORTS

    REC --- UC_LOGIN
    REC --- UC_DASH
    REC --- UC_REG
    REC --- UC_UPD
    REC --- UC_SEARCH
    REC --- UC_BOOK
    REC --- UC_RESCH
    REC --- UC_CANCEL
    REC --- UC_NOSHOW
    REC --- UC_CHECKIN
    REC --- UC_PRIO

    DOC --- UC_LOGIN
    DOC --- UC_DASH
    DOC --- UC_SEARCH
    DOC --- UC_FILE
    DOC --- UC_CALL
    DOC --- UC_START
    DOC --- UC_COMPLETE

    %% ---------------- actor associations (right side)
    UC_LOGIN --- PHA
    UC_DASH --- PHA
    UC_DISP --- PHA
    UC_REJECT --- PHA
    UC_INV --- PHA
    UC_RESTOCK --- PHA

    UC_LOGIN --- ACC
    UC_DASH --- ACC
    UC_PAY --- ACC
    UC_ADJUST --- ACC
    UC_MANUAL --- ACC
    UC_REPORTS --- ACC

    %% ---------------- <<include>> (base always performs the included use case)
    UC_LOGIN -. "#lt;#lt;include#gt;#gt;" .-> UC_CRED
    UC_REG -. "#lt;#lt;include#gt;#gt;" .-> UC_VALP
    UC_UPD -. "#lt;#lt;include#gt;#gt;" .-> UC_VALP
    UC_BOOK -. "#lt;#lt;include#gt;#gt;" .-> UC_SLOT
    UC_RESCH -. "#lt;#lt;include#gt;#gt;" .-> UC_SLOT
    UC_CHECKIN -. "#lt;#lt;include#gt;#gt;" .-> UC_TOKEN
    UC_CALL -. "#lt;#lt;include#gt;#gt;" .-> UC_ORDER
    UC_COMPLETE -. "#lt;#lt;include#gt;#gt;" .-> UC_VISITINV
    UC_RX -. "#lt;#lt;include#gt;#gt;" .-> UC_ALLERGY
    UC_DISP -. "#lt;#lt;include#gt;#gt;" .-> UC_STOCK
    UC_DISP -. "#lt;#lt;include#gt;#gt;" .-> UC_PHINV
    UC_BOOK -. "#lt;#lt;include#gt;#gt;" .-> UC_PERM
    UC_CHECKIN -. "#lt;#lt;include#gt;#gt;" .-> UC_PERM
    UC_COMPLETE -. "#lt;#lt;include#gt;#gt;" .-> UC_PERM
    UC_DISP -. "#lt;#lt;include#gt;#gt;" .-> UC_PERM
    UC_PAY -. "#lt;#lt;include#gt;#gt;" .-> UC_PERM
    UC_USERS -. "#lt;#lt;include#gt;#gt;" .-> UC_PERM

    %% ---------------- <<extend>> (extension adds optional behaviour to the base)
    UC_NORESP -. "#lt;#lt;extend#gt;#gt;" .-> UC_CALL
    UC_TESTS -. "#lt;#lt;extend#gt;#gt;" .-> UC_COMPLETE
    UC_RX -. "#lt;#lt;extend#gt;#gt;" .-> UC_COMPLETE
    UC_PARTIAL -. "#lt;#lt;extend#gt;#gt;" .-> UC_DISP
    UC_PARTPAY -. "#lt;#lt;extend#gt;#gt;" .-> UC_PAY
    UC_CSV -. "#lt;#lt;extend#gt;#gt;" .-> UC_REPORTS
    UC_FILE -. "#lt;#lt;extend#gt;#gt;" .-> UC_SEARCH

    classDef actor fill:#1f2937,stroke:#93c5fd,stroke-width:2px,color:#f9fafb
    classDef usecase fill:#eef2ff,stroke:#4f46e5,color:#111827
    classDef shared fill:#fef3c7,stroke:#d97706,color:#111827
    class ADM,REC,DOC,PHA,ACC actor
    class UC_REG,UC_UPD,UC_SEARCH,UC_FILE,UC_DEPT,UC_DOCS,UC_USERS,UC_SET,UC_BOOK,UC_RESCH,UC_CANCEL,UC_NOSHOW,UC_CHECKIN,UC_PRIO,UC_CALL,UC_START,UC_COMPLETE,UC_DISP,UC_REJECT,UC_INV,UC_RESTOCK,UC_PAY,UC_ADJUST,UC_MANUAL,UC_DASH,UC_REPORTS,UC_LOGIN usecase
    class UC_CRED,UC_PERM,UC_VALP,UC_SLOT,UC_TOKEN,UC_ORDER,UC_NORESP,UC_TESTS,UC_RX,UC_ALLERGY,UC_VISITINV,UC_STOCK,UC_PARTIAL,UC_PHINV,UC_PARTPAY,UC_CSV shared
```

## 2. Core System Class Diagram

Static structure of the real `com.careflow` packages: the abstract `User` hierarchy, the domain entities (which reference each other by id), builders, enums, the service layer and the repository/transaction abstractions. It also shows every design-pattern participant (State, Strategy, Decorator, Observer, Factory Method, Facade) with stereotypes, visibility, multiplicities, and inheritance, realization, composition, aggregation and dependency relationships.

Source: [`uml/02-class-diagram.mmd`](uml/02-class-diagram.mmd) · PNG: [`uml/png/02-class-diagram.png`](uml/png/02-class-diagram.png)

```mermaid
%% CareFlow - Core System Class Diagram
%% Namespaces are the real Java packages under com.careflow. Domain entities reference each
%% other by id (e.g. Appointment.patientId), so those associations are labelled with the id field.
%% Record components are private final fields with public accessors (stereotype <<record>>).
classDiagram
    direction TB

    namespace common {
        class Result~T~ {
            -T value
            -String error
            +ok(T value)$ Result~T~
            +fail(String error)$ Result~T~
            +isOk() boolean
            +isFailure() boolean
            +value() T
            +error() String
            +castFailure() Result~U~
            +map(Function~T,U~ mapper) Result~U~
        }
    }

    namespace exception {
        class CareFlowException {
            +CareFlowException(String message)
        }
        class StorageException {
            +StorageException(String message, Throwable cause)
        }
        class AccessDeniedException {
            -Permission permission
            +getPermission() Permission
        }
    }

    namespace model {
        class Identifiable {
            <<interface>>
            +getId() String
        }
        class User {
            <<abstract>>
            -String id
            -String username
            -String fullName
            -String passwordHash
            -String passwordSalt
            -boolean active
            +getRole()* Role
            +getPermissions()* Set~Permission~
            +can(Permission permission) boolean
            +setPassword(String hash, String salt) void
        }
        class AdministratorUser {
            -Set~Permission~ PERMISSIONS$
            +getRole() Role
        }
        class ReceptionistUser {
            -Set~Permission~ PERMISSIONS$
            +getRole() Role
        }
        class DoctorUser {
            -Set~Permission~ PERMISSIONS$
            -String doctorId
            +getRole() Role
            +getDoctorId() String
        }
        class PharmacistUser {
            -Set~Permission~ PERMISSIONS$
            +getRole() Role
        }
        class AccountantUser {
            -Set~Permission~ PERMISSIONS$
            +getRole() Role
        }
        class Patient {
            -String id
            -String fullName
            -String phone
            -LocalDate dateOfBirth
            -Gender gender
            -String bloodType
            -List~String~ allergies
            -LocalDateTime registeredAt
            +apply(PatientDetails details) void
            +toDetails() PatientDetails
            +hasAllergies() boolean
            +getAge(LocalDate today) int
        }
        class Department {
            -String id
            -String name
            -String description
            -boolean active
        }
        class Doctor {
            -String id
            -String fullName
            -String departmentId
            -String specialty
            -BigDecimal consultationFee
            -int slotMinutes
            -List~WorkingHours~ schedule
            -boolean active
            +hoursOn(LocalDate date) Optional~WorkingHours~
            +worksDuring(LocalDate date, LocalTime start, LocalTime end) boolean
        }
        class WorkingHours {
            <<record>>
            -DayOfWeek day
            -LocalTime start
            -LocalTime end
            +covers(LocalTime from, LocalTime to) boolean
        }
        class Appointment {
            -String id
            -String patientId
            -String doctorId
            -LocalDate date
            -LocalTime startTime
            -LocalTime endTime
            -String reason
            -AppointmentStatus status
            -LocalDateTime checkedInAt
            -LocalDateTime completedAt
            -String cancellationReason
            +state() AppointmentState
            +checkIn(LocalDateTime at) Result~Void~
            +start() Result~Void~
            +complete(LocalDateTime at) Result~Void~
            +cancel(String why) Result~Void~
            +markNoShow() Result~Void~
            +reschedule(LocalDate newDate, LocalTime newStart, LocalTime newEnd) Result~Void~
            -moveTo(Result~AppointmentStatus~ transition) Result~Void~
            +overlaps(LocalDate day, LocalTime from, LocalTime to) boolean
        }
        class QueueToken {
            -String id
            -String tokenNumber
            -String appointmentId
            -String patientId
            -String doctorId
            -QueuePriority priority
            -QueueStatus status
            -LocalDateTime checkedInAt
            -LocalDateTime queuedAt
            -LocalDateTime calledAt
            -int missedCalls
            +call(LocalDateTime at) void
            +requeue(LocalDateTime at) void
            +beginConsultation() void
            +finish(QueueStatus finalStatus, LocalDateTime at) void
            +waitedMinutes(LocalDateTime now) long
        }
        class Consultation {
            -String id
            -String appointmentId
            -String patientId
            -String doctorId
            -LocalDateTime completedAt
            -String symptoms
            -VitalSigns vitals
            -String diagnosis
            -String notes
            -List~String~ requestedTests
            -String prescriptionId
            +builder(String id, String appointmentId, String patientId, String doctorId)$ Builder
        }
        class ConsultationBuilder["Consultation.Builder"] {
            +vitals(VitalSigns vitals) Builder
            +diagnosis(String diagnosis) Builder
            +requestTests(List~String~ testNames) Builder
            +prescription(String prescriptionId) Builder
            +build() Consultation
        }
        class VitalSigns {
            <<record>>
            -String bloodPressure
            -Integer heartRate
            -Double temperature
            -Integer oxygenSaturation
            +none()$ VitalSigns
            +isEmpty() boolean
        }
        class Prescription {
            -String id
            -String consultationId
            -String patientId
            -String doctorId
            -LocalDateTime createdAt
            -List~PrescriptionItem~ items
            -PrescriptionStatus status
            -String rejectionReason
            +builder(String id, String patientId, String doctorId)$ Builder
            +recordDispensed(int index, int amount) void
            +reject(String reason) void
        }
        class PrescriptionBuilder["Prescription.Builder"] {
            +consultation(String consultationId) Builder
            +item(PrescriptionItem item) Builder
            +notes(String notes) Builder
            +build() Prescription
        }
        class PrescriptionItem {
            -String medicationId
            -String medicationName
            -String dosage
            -String frequency
            -int durationDays
            -int quantity
            -int dispensedQuantity
            +remainingQuantity() int
            +isFullyDispensed() boolean
            ~recordDispensed(int amount) void
        }
        class Medication {
            -String id
            -String name
            -String form
            -String strength
            -int stockQuantity
            -int reorderThreshold
            -BigDecimal unitPrice
            +getStockStatus() StockStatus
            +hasStock(int quantity) boolean
            +removeStock(int quantity) void
            +addStock(int quantity) void
        }
        class DispenseRecord {
            <<record>>
            -String id
            -String prescriptionId
            -String medicationId
            -int quantity
            -BigDecimal unitPrice
            -String dispensedBy
            -LocalDateTime dispensedAt
            +lineTotal() BigDecimal
        }
        class Invoice {
            -String id
            -String patientId
            -String consultationId
            -String title
            -List~InvoiceLine~ lines
            -BigDecimal discountPercent
            -BigDecimal insuranceCoveragePercent
            -String insuranceProvider
            -List~Payment~ payments
            +builder(String id, String patientId)$ Builder
            +charge() InvoiceCharge
            +getTotal() BigDecimal
            +getAmountPaid() BigDecimal
            +getBalance() BigDecimal
            +getState() InvoiceState
            +addPayment(Payment payment) void
            +setDiscountPercent(BigDecimal discountPercent) void
            +setInsurance(BigDecimal coveragePercent, String provider) void
        }
        class InvoiceBuilder["Invoice.Builder"] {
            +title(String title) Builder
            +consultation(String consultationId) Builder
            +lines(List~InvoiceLine~ lines) Builder
            +build() Invoice
        }
        class InvoiceLine {
            <<record>>
            -LineItemType type
            -String description
            -int quantity
            -BigDecimal unitPrice
            +total() BigDecimal
        }
        class Payment {
            <<record>>
            -String id
            -BigDecimal amount
            -PaymentMethod method
            -LocalDateTime paidAt
            -String recordedBy
            -String reference
        }
    }

    namespace enums {
        class Role {
            <<enumeration>>
            ADMINISTRATOR
            RECEPTIONIST
            DOCTOR
            PHARMACIST
            ACCOUNTANT
        }
        class Permission {
            <<enumeration>>
            VIEW_DASHBOARD
            MANAGE_USERS
            MANAGE_DEPARTMENTS
            MANAGE_DOCTORS
            MANAGE_SETTINGS
            VIEW_REPORTS
            VIEW_PATIENTS
            MANAGE_PATIENTS
            VIEW_APPOINTMENTS
            MANAGE_APPOINTMENTS
            VIEW_QUEUE
            MANAGE_QUEUE
            CALL_PATIENTS
            VIEW_MEDICAL_RECORDS
            CONDUCT_CONSULTATION
            VIEW_INVENTORY
            DISPENSE_MEDICATION
            MANAGE_INVENTORY
            VIEW_BILLING
            MANAGE_BILLING
        }
        class AppointmentStatus {
            <<enumeration>>
            BOOKED
            CHECKED_IN
            IN_PROGRESS
            COMPLETED
            CANCELLED
            NO_SHOW
            +occupiesSlot() boolean
            +isFinal() boolean
        }
        class QueueStatus {
            <<enumeration>>
            WAITING
            CALLED
            IN_CONSULTATION
            DONE
            NO_SHOW
            +isActive() boolean
        }
        class QueuePriority {
            <<enumeration>>
            NORMAL
            HIGH
            URGENT
            +weight() int
        }
        class PrescriptionStatus {
            <<enumeration>>
            PENDING
            PARTIALLY_DISPENSED
            DISPENSED
            REJECTED
            +isOpen() boolean
        }
        class InvoiceState {
            <<enumeration>>
            UNPAID
            PARTIALLY_PAID
            PAID
        }
        class StockStatus {
            <<enumeration>>
            IN_STOCK
            LOW_STOCK
            OUT_OF_STOCK
            +of(int quantity, int reorderThreshold)$ StockStatus
        }
        class LineItemType {
            <<enumeration>>
            CONSULTATION
            TEST
            MEDICATION
            OTHER
        }
        class PaymentMethod {
            <<enumeration>>
            CASH
            CARD
            INSURANCE
            BANK_TRANSFER
        }
    }

    namespace patterns.state {
        class AppointmentState {
            <<interface>>
            +status() AppointmentStatus
            +checkIn() Result~AppointmentStatus~
            +start() Result~AppointmentStatus~
            +complete() Result~AppointmentStatus~
            +cancel() Result~AppointmentStatus~
            +markNoShow() Result~AppointmentStatus~
            +canReschedule() boolean
            -refuse(String action) Result~AppointmentStatus~
        }
        class AppointmentStates {
            -Map~AppointmentStatus,AppointmentState~ STATES$
            +of(AppointmentStatus status)$ AppointmentState
        }
        class BookedState {
            +checkIn() Result~AppointmentStatus~
            +cancel() Result~AppointmentStatus~
            +markNoShow() Result~AppointmentStatus~
            +canReschedule() boolean
        }
        class CheckedInState {
            +start() Result~AppointmentStatus~
            +cancel() Result~AppointmentStatus~
            +markNoShow() Result~AppointmentStatus~
        }
        class InProgressState {
            +complete() Result~AppointmentStatus~
        }
        class FinalState {
            -AppointmentStatus status
            +status() AppointmentStatus
        }
    }

    namespace patterns.strategy {
        class QueueOrderingStrategy {
            <<interface>>
            +key() String
            +displayName() String
            +description() String
            +order(LocalDateTime now) Comparator~QueueToken~
        }
        class PriorityFirstStrategy {
            +String KEY$
            +order(LocalDateTime now) Comparator~QueueToken~
        }
        class ArrivalOrderStrategy {
            +String KEY$
            +order(LocalDateTime now) Comparator~QueueToken~
        }
        class FairWaitStrategy {
            +String KEY$
            ~int MINUTES_PER_LEVEL$
            +order(LocalDateTime now) Comparator~QueueToken~
            -effectivePriority(QueueToken token, LocalDateTime now) double
        }
        class QueueStrategies {
            -List~QueueOrderingStrategy~ ALL$
            +all()$ List~QueueOrderingStrategy~
            +byKey(String key)$ QueueOrderingStrategy
        }
    }

    namespace patterns.decorator {
        class InvoiceCharge {
            <<interface>>
            +amount() BigDecimal
            +adjustments() List~Adjustment~
        }
        class LineItemsCharge {
            -List~InvoiceLine~ lines
            +amount() BigDecimal
            +adjustments() List~Adjustment~
        }
        class ChargeDecorator {
            <<abstract>>
            -InvoiceCharge wrapped
            #delta(BigDecimal amountSoFar)* BigDecimal
            #label()* String
            +amount() BigDecimal
            +adjustments() List~Adjustment~
        }
        class DiscountDecorator {
            -BigDecimal percent
            #delta(BigDecimal amountSoFar) BigDecimal
            #label() String
        }
        class InsuranceCoverageDecorator {
            -BigDecimal coveragePercent
            -String provider
            #delta(BigDecimal amountSoFar) BigDecimal
            #label() String
        }
        class InvoicePricing {
            +of(Invoice invoice)$ InvoiceCharge
        }
    }

    namespace patterns.observer {
        class EventBus {
            -List~Subscription~ subscriptions
            +subscribe(HospitalEventListener listener, EventTopic... topics) Subscription
            +publish(EventTopic topic, String message) void
            +publish(HospitalEvent event) void
            ~remove(Subscription subscription) void
        }
        class Subscription["EventBus.Subscription"] {
            -EventBus bus
            -HospitalEventListener listener
            -Set~EventTopic~ topics
            +close() void
        }
        class HospitalEventListener {
            <<interface>>
            +onEvent(HospitalEvent event) void
        }
        class HospitalEvent {
            <<record>>
            -EventTopic topic
            -String message
        }
        class EventTopic {
            <<enumeration>>
            PATIENTS
            DIRECTORY
            APPOINTMENTS
            QUEUE
            CLINICAL
            PHARMACY
            STOCK_ALERT
            BILLING
            ACTIVITY
            USERS
            SETTINGS
        }
    }

    namespace patterns.factory {
        class UserFactory {
            +create(Role role, String id, String username, String fullName, String doctorId)$ User
        }
    }

    namespace patterns.facade {
        class HospitalFacade {
            -PatientService patients
            -AppointmentService appointments
            -QueueService queue
            -ConsultationService consultations
            -PharmacyService pharmacy
            -BillingService billing
            -TransactionManager transactions
            +bookAppointment(String patientId, String doctorId, LocalDate date, LocalTime start, String reason) Result~Appointment~
            +checkIn(String appointmentId, QueuePriority priority) Result~QueueToken~
            +cancelAppointment(String appointmentId, String reason) Result~Appointment~
            +callNextPatient(String doctorId) Result~QueueToken~
            +patientDidNotRespond(String tokenId) Result~QueueService.MissedCall~
            +startConsultation(String tokenId) Result~Appointment~
            +completeConsultation(String appointmentId, ConsultationDraft draft) Result~CompletedVisit~
            +dispense(String prescriptionId, Map~Integer,Integer~ quantities) Result~DispenseReceipt~
            +adjustInvoice(String invoiceId, BigDecimal discountPercent, BigDecimal coveragePercent, String insuranceProvider) Result~Invoice~
            +patientFile(String patientId) Optional~PatientFile~
        }
    }

    namespace service {
        class AccessGuard {
            <<interface>>
            +can(Permission permission) boolean
            +actorName() String
            +require(Permission permission) void
        }
        class AuthService {
            -ReadOnlyRepository~User~ users
            -PasswordHasher hasher
            -User currentUser
            +login(String username, String password) Result~User~
            +logout() void
            +currentUser() Optional~User~
        }
        class UserService {
            +create(Role role, String username, String fullName, String password, String doctorId) Result~User~
            +setActive(String userId, boolean active) Result~User~
        }
        class PatientService {
            -Repository~Patient~ patients
            +register(PatientDetails details) Result~Patient~
            +update(String patientId, PatientDetails details) Result~Patient~
            +search(String query) List~Patient~
        }
        class AppointmentService {
            -Repository~Appointment~ appointments
            -ReadOnlyRepository~Doctor~ doctors
            -ReadOnlyRepository~Department~ departments
            +book(String patientId, String doctorId, LocalDate date, LocalTime start, String reason) Result~Appointment~
            +reschedule(String appointmentId, LocalDate newDate, LocalTime newStart) Result~Appointment~
            +cancel(String appointmentId, String reason) Result~Appointment~
            +checkIn(String appointmentId) Result~Appointment~
            +start(String appointmentId) Result~Appointment~
            +complete(String appointmentId) Result~Appointment~
            +noShowFromQueue(String appointmentId) Result~Appointment~
            +slots(String doctorId, LocalDate date) List~TimeSlot~
            -bookableDoctor(String doctorId) Result~Doctor~
            -checkSlot(Doctor doctor, String patientId, LocalDate date, LocalTime start, String ignoreId) Result~LocalTime~
        }
        class QueueService {
            -Repository~QueueToken~ tokens
            -Supplier~QueueOrderingStrategy~ strategy
            -Supplier~Integer~ maxMissedCalls
            +enqueue(Appointment appointment, QueuePriority priority) Result~QueueToken~
            +callNext(String doctorId) Result~QueueToken~
            +markNoResponse(String tokenId) Result~MissedCall~
            +beginConsultation(String tokenId) Result~QueueToken~
            +close(String tokenId, QueueStatus finalStatus) Result~QueueToken~
            +changePriority(String tokenId, QueuePriority priority) Result~QueueToken~
            +waiting(String doctorId) List~QueueToken~
        }
        class ConsultationService {
            -Repository~Consultation~ consultations
            -Repository~Prescription~ prescriptions
            -ReadOnlyRepository~Medication~ medications
            +record(String appointmentId, String patientId, String doctorId, ConsultationDraft draft) Result~Outcome~
            +historyFor(String patientId) List~Consultation~
            -validate(ConsultationDraft draft, Patient patient) Validation
        }
        class PharmacyService {
            -Repository~Medication~ medications
            -Repository~Prescription~ prescriptions
            -Repository~DispenseRecord~ dispenseRecords
            +dispense(String prescriptionId, Map~Integer,Integer~ quantities) Result~DispenseOutcome~
            +reject(String prescriptionId, String reason) Result~Prescription~
            +restock(String medicationId, int quantity) Result~Medication~
            +lowStock() List~Medication~
            -announceStockLevel(Medication medication) void
        }
        class BillingService {
            -Repository~Invoice~ invoices
            +issue(String patientId, String title, String consultationId, List~InvoiceLine~ lines) Result~Invoice~
            +createManual(String patientId, String title, List~InvoiceLine~ lines) Result~Invoice~
            +applyDiscount(String invoiceId, BigDecimal percent) Result~Invoice~
            +applyInsurance(String invoiceId, BigDecimal coveragePercent, String provider) Result~Invoice~
            +recordPayment(String invoiceId, BigDecimal amount, PaymentMethod method, String reference) Result~Invoice~
        }
        class ActivityLog {
            -Repository~ActivityEntry~ entries
            +record(ActivityCategory category, String message) void
            +recent(int limit) List~ActivityEntry~
        }
        class ConsultationDraft {
            <<record>>
            -String symptoms
            -VitalSigns vitals
            -String diagnosis
            -String notes
            -List~String~ requestedTests
            -List~PrescriptionLine~ prescription
        }
    }

    namespace repository {
        class ReadOnlyRepository~T~ {
            <<interface>>
            +findById(String id) Optional~T~
            +findAll() List~T~
            +findWhere(Predicate~T~ condition) List~T~
            +existsById(String id) boolean
            +ids() List~String~
            +count() int
        }
        class Repository~T~ {
            <<interface>>
            +save(T entity) void
            +saveAll(Collection~T~ entities) void
            +deleteById(String id) boolean
        }
        class Snapshotable {
            <<interface>>
            +snapshot() Object
            +restore(Object snapshot) void
        }
        class InMemoryRepository~T~ {
            -Map~String,JsonElement~ rows
            -Class~T~ type
            -JsonCodec codec
            +save(T entity) void
            +snapshot() Object
            +restore(Object snapshot) void
            #persist() void
        }
        class JsonFileRepository~T~ {
            -Path file
            -String loadWarning
            -load() void
            -backUpCorruptFile() void
            #persist() void
            +loadWarning() Optional~String~
        }
        class TransactionManager {
            <<interface>>
            +inTransaction(Supplier~Result~T~~ work) Result~T~
        }
        class SnapshotTransactionManager {
            -List~Snapshotable~ participants
            -int depth
            +inTransaction(Supplier~Result~T~~ work) Result~T~
            -rollback(List~Object~ snapshots) void
        }
        class DataStore {
            +Repository~Patient~ patients
            +Repository~Appointment~ appointments
            +Repository~Invoice~ invoices
            +openFolder(Path folder)$ DataStore
            +inMemory()$ DataStore
            +transactions() TransactionManager
        }
    }

    %% ================= inheritance (generalization)
    RuntimeException <|-- CareFlowException
    CareFlowException <|-- StorageException
    CareFlowException <|-- AccessDeniedException
    User <|-- AdministratorUser
    User <|-- ReceptionistUser
    User <|-- DoctorUser
    User <|-- PharmacistUser
    User <|-- AccountantUser
    ReadOnlyRepository <|-- Repository
    InMemoryRepository <|-- JsonFileRepository
    ChargeDecorator <|-- DiscountDecorator
    ChargeDecorator <|-- InsuranceCoverageDecorator

    %% ================= interface realization
    Identifiable <|.. User
    Identifiable <|.. Patient
    Identifiable <|.. Department
    Identifiable <|.. Doctor
    Identifiable <|.. Appointment
    Identifiable <|.. QueueToken
    Identifiable <|.. Consultation
    Identifiable <|.. Prescription
    Identifiable <|.. Medication
    Identifiable <|.. DispenseRecord
    Identifiable <|.. Invoice
    AccessGuard <|.. AuthService
    AppointmentState <|.. BookedState
    AppointmentState <|.. CheckedInState
    AppointmentState <|.. InProgressState
    AppointmentState <|.. FinalState
    QueueOrderingStrategy <|.. PriorityFirstStrategy
    QueueOrderingStrategy <|.. ArrivalOrderStrategy
    QueueOrderingStrategy <|.. FairWaitStrategy
    InvoiceCharge <|.. LineItemsCharge
    InvoiceCharge <|.. ChargeDecorator
    Repository <|.. InMemoryRepository
    Snapshotable <|.. InMemoryRepository
    TransactionManager <|.. SnapshotTransactionManager

    %% ================= composition (part cannot exist without the whole)
    Doctor "1" *-- "1..*" WorkingHours : schedule
    Consultation "1" *-- "0..1" VitalSigns : vitals
    Prescription "1" *-- "1..*" PrescriptionItem : items
    Invoice "1" *-- "1..*" InvoiceLine : lines
    Invoice "1" *-- "0..*" Payment : payments
    EventBus "1" *-- "0..*" Subscription : subscriptions

    %% ================= aggregation (shared, injected collaborators)
    HospitalFacade "1" o-- "1" AppointmentService
    HospitalFacade "1" o-- "1" QueueService
    HospitalFacade "1" o-- "1" ConsultationService
    HospitalFacade "1" o-- "1" PharmacyService
    HospitalFacade "1" o-- "1" BillingService
    HospitalFacade "1" o-- "1" PatientService
    ChargeDecorator "1" o-- "1" InvoiceCharge : wrapped
    SnapshotTransactionManager "1" o-- "1..*" Snapshotable : participants
    DataStore "1" o-- "13" Repository : opens

    %% ================= associations (domain links are id references)
    Doctor "0..*" --> "1" Department : departmentId
    DoctorUser "0..1" --> "1" Doctor : doctorId
    Appointment "0..*" --> "1" Patient : patientId
    Appointment "0..*" --> "1" Doctor : doctorId
    Appointment "1" --> "1" AppointmentStatus : status
    QueueToken "0..*" --> "1" Appointment : appointmentId
    QueueToken "1" --> "1" QueuePriority : priority
    QueueToken "1" --> "1" QueueStatus : status
    Consultation "0..1" --> "1" Appointment : appointmentId
    Consultation "1" --> "0..1" Prescription : prescriptionId
    Prescription "1" --> "1" PrescriptionStatus : status
    PrescriptionItem "0..*" --> "1" Medication : medicationId
    DispenseRecord "0..*" --> "1" Prescription : prescriptionId
    DispenseRecord "0..*" --> "1" Medication : medicationId
    Invoice "0..*" --> "1" Patient : patientId
    Invoice "0..*" --> "0..1" Consultation : consultationId
    InvoiceLine "0..*" --> "1" LineItemType : type
    Payment "0..*" --> "1" PaymentMethod : method
    AccessDeniedException "0..*" --> "1" Permission : permission
    Subscription "0..*" --> "1" HospitalEventListener : listener
    HospitalEvent "0..*" --> "1" EventTopic : topic
    HospitalFacade "1" --> "1" TransactionManager : transactions
    QueueService "1" --> "1" QueueOrderingStrategy : strategy.get()
    QueueService "1" --> "1" Repository : tokens
    AppointmentService "1" --> "1" Repository : appointments
    PharmacyService "1" --> "3" Repository : medications, prescriptions, dispenseRecords
    BillingService "1" --> "1" Repository : invoices
    AuthService "1" --> "1" ReadOnlyRepository : users
    AuthService "1" --> "0..1" User : currentUser
    AppointmentService "1" --> "1" AccessGuard : access
    QueueService "1" --> "1" AccessGuard : access
    ConsultationService "1" --> "1" AccessGuard : access
    PharmacyService "1" --> "1" AccessGuard : access
    BillingService "1" --> "1" AccessGuard : access
    AppointmentService "1" --> "1" EventBus : events
    QueueService "1" --> "1" EventBus : events
    PharmacyService "1" --> "1" EventBus : events
    BillingService "1" --> "1" EventBus : events
    AppointmentService "1" --> "1" ActivityLog : activity

    %% ================= dependencies (uses / creates / throws)
    User ..> Role : getRole()
    User ..> Permission : getPermissions()
    Appointment ..> AppointmentStates : state()
    AppointmentStates ..> AppointmentState : maps status to
    Appointment ..> Result : returns
    Invoice ..> InvoicePricing : charge()
    Invoice ..> InvoiceState : getState()
    Medication ..> StockStatus : getStockStatus()
    InvoicePricing ..> LineItemsCharge : creates
    InvoicePricing ..> DiscountDecorator : creates
    InvoicePricing ..> InsuranceCoverageDecorator : creates
    QueueStrategies ..> QueueOrderingStrategy : byKey()
    UserFactory ..> User : creates subclass by Role
    UserService ..> UserFactory : create()
    ConsultationBuilder ..> Consultation : build()
    PrescriptionBuilder ..> Prescription : build()
    InvoiceBuilder ..> Invoice : build()
    ConsultationService ..> ConsultationBuilder : uses
    ConsultationService ..> PrescriptionBuilder : uses
    ConsultationService ..> ConsultationDraft : record()
    BillingService ..> InvoiceBuilder : uses
    PharmacyService ..> DispenseRecord : creates
    HospitalFacade ..> ConsultationDraft : completeConsultation()
    AccessGuard ..> AccessDeniedException : throws
    JsonFileRepository ..> StorageException : throws
    SnapshotTransactionManager ..> Result : returns
    DataStore ..> JsonFileRepository : creates
```

## 3. Sequence Diagram #1 - Appointment Booking & Validation

Traces `BookingDialog` → `ViewContext.submit` → `HospitalFacade.bookAppointment` → `SnapshotTransactionManager.inTransaction` → `AppointmentService.book`. `alt` branches cover the permission check and each rule in `bookableDoctor`/`checkSlot` (inactive doctor, closed department, past slot, outside working hours, off-grid start, conflicting slot). The happy path ends with the atomic JSON write and Observer events. Any failure rolls the snapshots back and is shown in the dialog.

Source: [`uml/03-sequence-appointment-booking.mmd`](uml/03-sequence-appointment-booking.mmd) · PNG: [`uml/png/03-sequence-appointment-booking.png`](uml/png/03-sequence-appointment-booking.png)

```mermaid
%% CareFlow - Sequence Diagram #1: Appointment booking & validation
%% Traces BookingDialog -> ViewContext.submit -> HospitalFacade.bookAppointment ->
%% SnapshotTransactionManager.inTransaction -> AppointmentService.book -> JsonFileRepository.
sequenceDiagram
    autonumber
    actor R as Receptionist
    participant BD as BookingDialog (UI)
    participant VC as ViewContext
    participant HF as HospitalFacade
    participant TX as SnapshotTransactionManager
    participant AS as AppointmentService
    participant AG as AuthService<br/>(AccessGuard)
    participant RO as ReadOnlyRepository<br/>(patients, doctors, departments)
    participant AR as JsonFileRepository<br/>(appointments)
    participant FS as appointments.json (disk)
    participant AL as ActivityLog
    participant EB as EventBus
    participant OV as Open views (Observers)

    R->>BD: choose patient, doctor and date
    BD->>AS: slots(doctorId, date)
    AS->>RO: doctors.findById(doctorId)
    AS->>AR: findWhere(same doctor and date)
    AS-->>BD: List of TimeSlot (free / taken / past)
    R->>BD: pick a free slot and press "Book"
    BD->>VC: submit(dialog, operation, "Appointment booked", ...)
    VC->>HF: bookAppointment(patientId, doctorId, date, start, reason)
    HF->>TX: inTransaction(work)
    loop every participant (all 13 InMemoryRepository instances)
        TX->>AR: snapshot()
        AR-->>TX: copy of rows map
    end
    TX->>AS: work.get() calls book(patientId, doctorId, date, start, reason)
    AS->>AG: require(Permission.MANAGE_APPOINTMENTS)

    alt current user lacks MANAGE_APPOINTMENTS
        AG--xAS: throw AccessDeniedException
        AS--xTX: exception propagates
        TX->>AR: rollback(snapshots) calls restore(snapshot)
        TX--xVC: rethrow AccessDeniedException
        VC->>BD: overlay.error("Not allowed", message)
    else permission granted
        AS->>RO: patients.findById(patientId)
        AS->>AS: bookableDoctor(doctorId)
        AS->>RO: doctors.findById(doctorId)
        AS->>RO: departments.findById(doctor.departmentId)
        AS->>AS: checkSlot(doctor, patientId, date, start, ignoreId = null)
        AS->>AS: doctor.hoursOn(date) and WorkingHours.covers(start, end)
        AS->>AR: findAll() to test overlaps(date, start, end) for doctor and patient

        alt patient not found
            AS-->>TX: Result.fail("No patient with ID {patientId} exists. Register the patient first.")
        else doctor inactive [doctor.isActive() == false]
            AS-->>TX: Result.fail("{doctorName} is inactive and cannot take new appointments.")
        else department closed [department.isActive() == false]
            AS-->>TX: Result.fail("{doctorName}'s department is closed.")
        else slot in the past [date + start before now(clock)]
            AS-->>TX: Result.fail("Appointments cannot be booked in the past.")
        else outside working hours [hoursOn(date) empty or covers(start, end) false]
            AS-->>TX: Result.fail("{start} is outside {doctorName}'s working hours ({from}-{to}).")
        else not on the slot grid [minutes from day start % slotMinutes != 0]
            AS-->>TX: Result.fail("Appointments with {doctorName} start every {slotMinutes} minutes. Pick one of the listed slots.")
        else conflicting slot [doctorBusy or patientBusy, status.occupiesSlot()]
            AS-->>TX: Result.fail("That slot is already booked..." or "The patient already has another appointment at that time.")
        else all checks pass
            AS->>AS: IdGenerator.next("APT-", 10001, appointments.ids(), 5)
            AS->>AS: new Appointment(id, patientId, doctorId, date, start, end, reason, now) with status BOOKED
            AS->>AR: save(appointment)
            AR->>AR: rows.put(id, codec.toTree(appointment))
            AR->>FS: persist() writes appointments.json.tmp
            AR->>FS: Files.move(tmp, appointments.json, ATOMIC_MOVE)
            AS->>AL: record(ActivityCategory.APPOINTMENT, "Booked {patient} with {doctor} on {day} at {time}")
            AL->>EB: publish(EventTopic.ACTIVITY, message)
            AS->>EB: publish(EventTopic.APPOINTMENTS, "Appointment booked")
            EB-)OV: onEvent(event) via FxEvents, then View.requestRefresh()
            AS-->>TX: Result.ok(appointment)
        end

        alt result.isFailure()
            loop every participant
                TX->>AR: restore(snapshot) and persist()
            end
            TX-->>HF: Result.fail(message)
            HF-->>VC: Result.fail(message)
            VC->>BD: dialog.showError(message), dialog stays open
            BD-->>R: shows the reason, receptionist picks another slot
        else result.isOk()
            TX-->>HF: Result.ok(appointment)
            HF-->>VC: Result.ok(appointment)
            VC->>BD: dialog.close()
            VC-->>R: overlay.success("Appointment booked", patient, doctor, date and time)
        end
    end
```

## 4. Sequence Diagram #2 - Consultation Completion

Follows `HospitalFacade.completeConsultation` inside one transaction. `ConsultationService.record` validates the draft and builds the `Prescription` and `Consultation`, then `InProgressState` moves the appointment to `COMPLETED`. Next, `QueueService.close` sets the token to `DONE` and `BillingService.issue` creates the visit invoice. Finally, the `EventBus` broadcast refreshes `DashboardView`, the queue and pharmacy screens, and the sidebar badges on the FX thread.

Source: [`uml/04-sequence-consultation-completion.mmd`](uml/04-sequence-consultation-completion.mmd) · PNG: [`uml/png/04-sequence-consultation-completion.png`](uml/png/04-sequence-consultation-completion.png)

```mermaid
%% CareFlow - Sequence Diagram #2: Consultation completion
%% HospitalFacade.completeConsultation runs consultation, prescription, appointment, queue token,
%% invoice and activity entry in ONE snapshot transaction, then the EventBus refreshes the UI.
sequenceDiagram
    autonumber
    actor D as Doctor
    participant CV as ConsultationView (UI)
    participant VC as ViewContext
    participant HF as HospitalFacade
    participant TX as SnapshotTransactionManager
    participant AS as AppointmentService
    participant AP as Appointment
    participant ST as InProgressState
    participant CS as ConsultationService
    participant QS as QueueService
    participant DS as DoctorService
    participant BS as BillingService
    participant AL as ActivityLog
    participant RP as JsonFileRepository<br/>(consultations, prescriptions,<br/>appointments, queue, invoices)
    participant EB as EventBus
    participant UI as DashboardView / QueueView /<br/>PharmacyView / AppShell

    D->>CV: enter symptoms, vitals, diagnosis, notes,<br/>tests and prescription lines, press "Complete"
    CV->>CV: form.draft() builds ConsultationDraft
    CV->>VC: attempt(() -> hospital().completeConsultation(...))
    VC->>HF: completeConsultation(appointmentId, draft)
    HF->>TX: inTransaction(work)
    TX->>RP: snapshot() on all 13 repositories
    TX->>HF: work.get()
    HF->>AS: find(appointmentId)
    AS-->>HF: Optional of Appointment

    alt appointment missing or status != IN_PROGRESS
        HF-->>TX: Result.fail("Start the consultation before completing it.")
    else appointment is IN_PROGRESS
        HF->>CS: record(appointmentId, patientId, doctorId, draft)
        CS->>CS: access.require(CONDUCT_CONSULTATION), patients.findById(patientId)
        CS->>CS: validate(draft, patient): diagnosis, vitals ranges,<br/>MedicalTest.byName(test), dosage/frequency/quantity, allergies

        alt Validation.hasErrors()
            CS-->>HF: v.toFailure() (every message joined by new lines)
            HF-->>TX: recorded.castFailure()
        else draft is valid
            CS->>CS: IdGenerator.next("C-", 5001, ...)
            opt draft.prescription() not empty
                CS->>CS: Prescription.builder(RX id, patientId, doctorId)<br/>.consultation().notes().createdAt()
                CS->>CS: builder.item(new PrescriptionItem(...)) per line, build() with status PENDING
            end
            CS->>CS: Consultation.builder(id, appointmentId, patientId, doctorId)<br/>.symptoms().vitals().diagnosis().notes().requestTests()<br/>.prescription(rxId).completedAt(now).build()
            opt prescription != null
                CS->>RP: prescriptions.save(prescription)
                CS->>EB: publish(PHARMACY, "New prescription RX-...")
            end
            CS->>RP: consultations.save(consultation)
            CS->>EB: publish(CLINICAL, "Consultation recorded")
            CS-->>HF: Result.ok(Outcome(consultation, prescription))

            HF->>AS: complete(appointmentId)
            AS->>AS: access.require(CONDUCT_CONSULTATION), transition(...)
            AS->>AP: complete(now)
            AP->>ST: state().complete()  (AppointmentStates.of(IN_PROGRESS))
            ST-->>AP: Result.ok(COMPLETED)
            AP->>AP: moveTo(...) sets status = COMPLETED, completedAt = now
            AS->>RP: appointments.save(appointment)
            AS->>EB: publish(APPOINTMENTS, "Appointment completed")
            AS-->>HF: Result.ok(appointment)

            HF->>QS: forAppointment(appointmentId) filtered by status.isActive()
            opt active queue token exists
                HF->>QS: close(tokenId, QueueStatus.DONE)
                QS->>QS: token.finish(DONE, now)
                QS->>RP: tokens.save(token)
                QS->>EB: publish(QUEUE, "A-0nn left the queue")
            end

            HF->>DS: find(doctorId)
            HF->>HF: InvoiceLine(CONSULTATION, "Consultation - doctor", 1, consultationFee)<br/>+ InvoiceLine(TEST, test, 1, MedicalTest price) per requested test
            HF->>BS: issue(patientId, "Visit with doctor", consultationId, lines)
            BS->>BS: patients.existsById, drop quantity 0 lines, reject negative prices
            BS->>BS: Invoice.builder(INV id, patientId).title().consultation().lines().createdAt().build()
            BS->>RP: invoices.save(invoice)  (state UNPAID: amountPaid == 0)
            BS->>EB: publish(BILLING, "Invoice INV-... issued")
            BS-->>HF: Result.ok(invoice)

            HF->>AL: record(CLINICAL, "doctor completed a consultation with patient - diagnosis")
            AL->>RP: activity entries.save(ActivityEntry)
            AL->>EB: publish(ACTIVITY, message)
            HF-->>TX: Result.ok(CompletedVisit(consultation, prescription, invoice))
        end
    end

    alt result.isFailure() or StorageException thrown
        TX->>RP: rollback(snapshots): restore(snapshot) on every repository
        TX-->>HF: Result.fail(message)
        HF-->>VC: Result.fail(message)
        VC-->>CV: Optional of failed Result
        CV-->>D: error lines shown under the form, nothing saved
    else result.isOk()
        TX-->>HF: Result.ok(CompletedVisit)
        HF-->>VC: Result.ok(CompletedVisit)
        VC-->>CV: Optional of Result
        CV-->>D: overlay().success("Visit with patient completed",<br/>"Invoice INV-... issued ... Prescription RX-... sent to the pharmacy.")
        CV->>CV: requestRefresh()
    end

    Note over EB,UI: Observer broadcast: each publish() loops over Subscriptions whose topics match.<br/>FxEvents wraps listeners with Platform.runLater, so views refresh after the transaction returns,<br/>and View.requestRefresh() coalesces the burst of events into one refresh per view.
    par dashboard
        EB-)UI: onEvent(ACTIVITY / APPOINTMENTS / QUEUE / BILLING / PHARMACY)
        UI->>UI: DashboardView.refresh() calls reports().dashboard()
    and sidebar badges
        EB-)UI: onEvent(QUEUE / PHARMACY)
        UI->>UI: AppShell.updateBadges() calls queue().waiting(doctorId)
    and pharmacy and queue screens
        EB-)UI: onEvent(PHARMACY), onEvent(QUEUE)
        UI->>UI: PharmacyView / QueueView refresh()
    end
```

## 5. Activity Diagram - End-to-End Patient Visit

Operational workflow in four swimlanes. The receptionist looks up or registers the patient, books (with a slot-validation loop) and checks in with a priority. The doctor calls the next patient (with the `missedCalls` / `maxMissedCalls` no-response loop) and completes the consultation. After the fork, the pharmacist dispenses in full or in part, or rejects, while the accountant adjusts invoices and records payments until the balance reaches zero.

Source: [`uml/05-activity-patient-journey.mmd`](uml/05-activity-patient-journey.mmd) · PNG: [`uml/png/05-activity-patient-journey.png`](uml/png/05-activity-patient-journey.png)

```mermaid
%% CareFlow - Activity Diagram: end-to-end patient visit (rendered as a Mermaid flowchart)
%% Swimlanes are the four operational roles. Decisions mirror real guards in the services:
%% PatientValidator, AppointmentService.checkSlot, QueueService.markNoResponse,
%% ConsultationService.validate, PharmacyService.dispense and BillingService.recordPayment.
flowchart TD
    subgraph LANE_R["Receptionist"]
        direction TB
        START((Start))
        R1["Search patient by name, ID or phone<br/>(PatientService.search)"]
        R2{"Patient found?"}
        R3["Register patient<br/>(PatientService.register)"]
        R4{"Details valid and<br/>not a duplicate?"}
        R5["Correct the reported fields"]
        R6["Choose doctor and date,<br/>view slot grid (AppointmentService.slots)"]
        R7["Pick a free slot and book<br/>(HospitalFacade.bookAppointment)"]
        R8{"Slot valid?<br/>doctor active, department open,<br/>within working hours, not past, no overlap"}
        R9["Appointment BOOKED"]
        R10{"Patient arrives on<br/>the appointment day?"}
        R11{"Cancelled in advance?"}
        R12["Cancel appointment<br/>status CANCELLED"]
        R13["Mark no-show<br/>status NO_SHOW"]
        R14["Check in with priority NORMAL / HIGH / URGENT<br/>(HospitalFacade.checkIn)"]
        R15["Appointment CHECKED_IN, token A-nnn WAITING,<br/>ordered by active QueueOrderingStrategy"]
        END_R1(((End)))
        END_R2(((End)))
    end

    subgraph LANE_D["Doctor"]
        direction TB
        D1["Call next patient<br/>(HospitalFacade.callNextPatient)<br/>token CALLED"]
        D2{"Patient responds?"}
        D3["Mark not responding<br/>(patientDidNotRespond), missedCalls + 1"]
        D4{"missedCalls >=<br/>maxMissedCalls?"}
        D5["Requeue: token back to WAITING"]
        D6["Token NO_SHOW and<br/>appointment NO_SHOW"]
        D7["Start consultation<br/>token IN_CONSULTATION, appointment IN_PROGRESS"]
        D8["Record symptoms, vitals, diagnosis,<br/>notes and requested tests"]
        D9{"Medication needed?"}
        D10["Add prescription lines<br/>(dosage, frequency, duration, quantity)"]
        D11["Complete consultation<br/>(HospitalFacade.completeConsultation)"]
        D12{"Draft valid?<br/>diagnosis set, vitals in range,<br/>no allergy clash"}
        D13["Fix the listed errors"]
        D14["One transaction: Consultation saved, Prescription PENDING,<br/>appointment COMPLETED, token DONE, visit invoice UNPAID"]
        FORK[" "]
        END_D(((End)))
    end

    subgraph LANE_P["Pharmacist"]
        direction TB
        P0{"Prescription written?"}
        P1["Review pending prescription<br/>(PharmacyService.pending)"]
        P2{"Stock covers the<br/>remaining quantity?"}
        P3{"Some stock available?"}
        P4["Dispense the available quantity<br/>(HospitalFacade.dispense)<br/>status PARTIALLY_DISPENSED"]
        P5{"Reject or wait<br/>for restock?"}
        P6["Reject with reason<br/>status REJECTED"]
        P7["Restock medication<br/>(PharmacyService.restock)"]
        P8["Dispense in full<br/>(HospitalFacade.dispense)<br/>status DISPENSED"]
        P9["Stock decremented, DispenseRecord logged,<br/>pharmacy invoice issued, STOCK_ALERT if low"]
        END_P(((End)))
    end

    subgraph LANE_A["Accountant"]
        direction TB
        A1["Open outstanding invoice<br/>(BillingService.outstanding)"]
        A2{"Discount or insurance<br/>applies?"}
        A3["Adjust invoice<br/>(HospitalFacade.adjustInvoice)<br/>DiscountDecorator then InsuranceCoverageDecorator"]
        A4["Record payment<br/>(BillingService.recordPayment)"]
        A5{"0 #lt; amount #lt;= balance<br/>and method chosen?"}
        A6["Payment refused, re-enter amount"]
        A7{"balance == 0?"}
        A8["Invoice PARTIALLY_PAID,<br/>wait for the next instalment"]
        A9["Invoice PAID"]
        END_A(((End)))
    end

    %% ---------------- Receptionist flow
    START --> R1 --> R2
    R2 -->|no| R3 --> R4
    R4 -->|no| R5 --> R3
    R4 -->|yes| R6
    R2 -->|yes| R6
    R6 --> R7 --> R8
    R8 -->|no| R6
    R8 -->|yes| R9 --> R10
    R10 -->|no| R11
    R11 -->|yes| R12 --> END_R1
    R11 -->|no| R13 --> END_R2
    R10 -->|yes| R14 --> R15 --> D1

    %% ---------------- Doctor flow (including the no-response loop)
    D1 --> D2
    D2 -->|no| D3 --> D4
    D4 -->|no| D5 --> D1
    D4 -->|yes| D6 --> END_D
    D2 -->|yes| D7 --> D8 --> D9
    D9 -->|yes| D10 --> D11
    D9 -->|no| D11
    D11 --> D12
    D12 -->|no| D13 --> D8
    D12 -->|yes| D14 --> FORK

    %% ---------------- fork: pharmacy and billing continue in parallel
    FORK --> P0
    FORK --> A1

    %% ---------------- Pharmacist flow
    P0 -->|no| END_P
    P0 -->|yes| P1 --> P2
    P2 -->|yes| P8 --> P9
    P2 -->|no| P3
    P3 -->|yes| P4 --> P9
    P3 -->|no| P5
    P5 -->|reject| P6 --> END_P
    P5 -->|wait| P7 --> P1
    P9 -->|still PARTIALLY_DISPENSED| P7
    P9 -->|pharmacy invoice| A1

    %% ---------------- Accountant flow
    A1 --> A2
    A2 -->|yes| A3 --> A4
    A2 -->|no| A4
    A4 --> A5
    A5 -->|no| A6 --> A4
    A5 -->|yes| A7
    A7 -->|no| A8 --> A4
    A7 -->|yes| A9 --> END_A

    classDef bar fill:#111827,stroke:#111827,color:#111827
    classDef decision fill:#fef3c7,stroke:#d97706,color:#111827
    classDef terminal fill:#111827,stroke:#111827,color:#ffffff
    class FORK bar
    class R2,R4,R8,R10,R11,D2,D4,D9,D12,P0,P2,P3,P5,A2,A5,A7 decision
    class START,END_R1,END_R2,END_D,END_P,END_A terminal
```

## 6. State Diagram #1 - Appointment Lifecycle

Every `AppointmentStatus` value with the transitions the State pattern classes allow (`BookedState`, `CheckedInState`, `InProgressState`, `FinalState`). Labels follow `event [guard] / action`, using the guards the services enforce (check-in only on the appointment day, no-show after the missed-call limit). `COMPLETED`, `CANCELLED` and `NO_SHOW` are terminal: `FinalState` refuses every further event.

Source: [`uml/06-state-appointment.mmd`](uml/06-state-appointment.mmd) · PNG: [`uml/png/06-state-appointment.png`](uml/png/06-state-appointment.png)

```mermaid
%% CareFlow - State Diagram #1: Appointment lifecycle
%% States are the AppointmentStatus enum. Allowed transitions come from the State pattern classes
%% BookedState, CheckedInState, InProgressState and FinalState (patterns/state); guards come from
%% AppointmentService, QueueService and HospitalFacade. Label format: event [guard] / action.
stateDiagram-v2
    direction LR

    [*] --> BOOKED : book() [patient exists, doctor active, department open, slot in future, within working hours, on slot grid, no overlap] / status = BOOKED

    BOOKED --> BOOKED : reschedule(newDate, newStart) [canReschedule() and checkSlot ok] / date and times replaced
    BOOKED --> CHECKED_IN : checkIn(at) [date == today] / checkedInAt = at, QueueService.enqueue() issues WAITING token
    BOOKED --> CANCELLED : cancel(why) / cancellationReason = why
    BOOKED --> NO_SHOW : markNoShow() [receptionist, MANAGE_APPOINTMENTS]

    CHECKED_IN --> IN_PROGRESS : start() [queue token CALLED, beginConsultation ok] / token IN_CONSULTATION
    CHECKED_IN --> CANCELLED : cancel(why) or cancelFromQueue(why) / active token closed as DONE
    CHECKED_IN --> NO_SHOW : noShowFromQueue() [missedCalls >= maxMissedCalls] / token NO_SHOW

    IN_PROGRESS --> COMPLETED : complete(at) [ConsultationService.record ok, diagnosis present] / completedAt = at, token DONE, invoice issued

    COMPLETED --> [*]
    CANCELLED --> [*]
    NO_SHOW --> [*]

    BOOKED : BOOKED
    BOOKED : occupiesSlot() = true
    BOOKED : canReschedule() = true
    CHECKED_IN : CHECKED_IN
    CHECKED_IN : occupiesSlot() = true
    IN_PROGRESS : IN_PROGRESS
    IN_PROGRESS : occupiesSlot() = true
    COMPLETED : COMPLETED
    COMPLETED : isFinal() = true
    CANCELLED : CANCELLED
    CANCELLED : isFinal() = true, slot released
    NO_SHOW : NO_SHOW
    NO_SHOW : isFinal() = true, slot released

    note right of IN_PROGRESS
        InProgressState only overrides complete().
        cancel(), markNoShow() and checkIn() fall back to the
        interface default refuse(), which returns Result.fail
        "Cannot cancel an appointment that is in progress."
    end note

    note left of COMPLETED
        Terminal states share one FinalState object per status.
        It overrides no event, so every further transition is
        refused and AppointmentStatus.isFinal() is true.
    end note
```

## 7. Extra #1 (Sequence Diagram #3) - Pharmacy Dispensing & Failure Rollback

`HospitalFacade.dispense` validates remaining quantity and stock (`Medication.hasStock`) before changing anything. It then decrements stock, records partial or full dispensing, logs `DispenseRecord`s and issues a pharmacy invoice. If the `invoices.json` write fails, `InMemoryRepository.save` reverts its row, and `SnapshotTransactionManager` catches the `StorageException` and restores all 13 repositories in memory and on disk, so inventory and prescriptions never diverge.

Source: [`uml/07-sequence-pharmacy-rollback.mmd`](uml/07-sequence-pharmacy-rollback.mmd) · PNG: [`uml/png/07-sequence-pharmacy-rollback.png`](uml/png/07-sequence-pharmacy-rollback.png)

```mermaid
%% CareFlow - Sequence Diagram #3: Pharmacy dispensing & failure rollback
%% HospitalFacade.dispense wraps PharmacyService.dispense and BillingService.issue in a snapshot
%% transaction, so stock, prescription, dispense log and invoice change together or not at all.
sequenceDiagram
    autonumber
    actor P as Pharmacist
    participant DD as DispenseDialog (UI)
    participant VC as ViewContext
    participant HF as HospitalFacade
    participant TX as SnapshotTransactionManager
    participant PS as PharmacyService
    participant RX as Prescription
    participant MD as Medication
    participant RP as JsonFileRepository<br/>(medications, prescriptions,<br/>dispensing, invoices)
    participant FS as JSON files (disk)
    participant BS as BillingService
    participant AL as ActivityLog
    participant EB as EventBus

    P->>DD: open pending prescription, enter quantity per item index
    DD->>PS: medication(id) per line to show the estimated total

    opt pharmacist rejects instead of dispensing
        P->>DD: "Reject" with a reason
        DD->>VC: submit(dialog, pharmacy().reject(prescriptionId, reason))
        VC->>PS: reject(prescriptionId, reason)
        PS->>PS: require(DISPENSE_MEDICATION), status.isOpen(), reason not blank
        PS->>RX: reject(reason) sets status REJECTED
        PS->>RP: prescriptions.save(prescription)
        PS->>EB: publish(PHARMACY, "Prescription rejected")
        PS-->>VC: Result.ok(prescription)
    end

    P->>DD: press "Dispense"
    DD->>VC: submit(dialog, hospital().dispense(id, quantities), "Medication dispensed", ...)
    VC->>HF: dispense(prescriptionId, Map of itemIndex to quantity)
    HF->>TX: inTransaction(work)
    loop every participant (13 repositories)
        TX->>RP: snapshot() keeps a copy of the rows map
    end
    TX->>HF: work.get()
    HF->>PS: dispense(prescriptionId, quantities)
    PS->>PS: access.require(DISPENSE_MEDICATION)
    PS->>RP: prescriptions.findById(prescriptionId)
    PS->>RX: getStatus().isOpen()

    loop each requested line (validation only, nothing changed yet)
        PS->>RX: items.get(index).remainingQuantity()
        PS->>RP: medications.findById(item.medicationId)
        PS->>MD: hasStock(requested total for this medication)
    end

    alt prescription not open [status DISPENSED or REJECTED]
        PS-->>HF: Result.fail("Prescription RX-... is already dispensed.")
    else quantity above remaining [quantity > remainingQuantity()]
        PS-->>HF: Result.fail("{medication}: only N left to dispense on this prescription.")
    else insufficient stock [!medication.hasStock(requested), e.g. stockQuantity == 0]
        PS-->>HF: Result.fail("{medication}: only N in stock (out of stock).")
    else all quantities are 0
        PS-->>HF: Result.fail("Enter a quantity to dispense for at least one medication.")
    else request is valid (full or partial)
        loop each line with quantity > 0
            PS->>MD: removeStock(quantity)
            PS->>RX: recordDispensed(index, quantity)
            RX->>RX: status = DISPENSED if every item isFullyDispensed()<br/>else PARTIALLY_DISPENSED
            PS->>PS: new DispenseRecord(IdGenerator "DSP-", ..., actorName, now)
        end
        PS->>RP: medications.save(medication) for each touched medication
        RP->>FS: write medications.json.tmp then ATOMIC_MOVE
        PS->>RP: prescriptions.save(prescription)
        RP->>FS: write prescriptions.json.tmp then ATOMIC_MOVE
        PS->>RP: dispenseRecords.save(record) for each record
        RP->>FS: write dispensing.json.tmp then ATOMIC_MOVE
        PS->>AL: record(PHARMACY, "Dispensed N item(s) for RX-... - partially dispensed")
        PS->>EB: publish(PHARMACY, "Medication dispensed")
        opt stock status changed to LOW_STOCK or OUT_OF_STOCK
            PS->>AL: announceStockLevel(medication) records "... is running low (N left)"
            PS->>EB: publish(STOCK_ALERT, message) then AppShell shows a warning toast
        end
        PS-->>HF: Result.ok(DispenseOutcome(prescription, records))
        HF->>HF: InvoiceLine(MEDICATION, medicationName, quantity, unitPrice) per record
        HF->>BS: issue(patientId, "Pharmacy - RX-...", consultationId, lines)
        BS->>RP: invoices.save(invoice)
        RP->>RP: rows.put(invoiceId, json)
        RP->>FS: write invoices.json.tmp then ATOMIC_MOVE

        alt disk write fails (IOException in persist)
            FS--xRP: IOException
            RP->>RP: InMemoryRepository.save puts the previous row back
            RP--xBS: throw StorageException("Could not save invoices.json")
            BS--xHF: StorageException propagates
            HF--xTX: StorageException propagates
            Note over TX,FS: catch (StorageException e) in inTransaction
            loop every participant
                TX->>RP: restore(snapshot): rows.clear(), rows.putAll(snapshot)
                RP->>FS: persist() rewrites medications, prescriptions,<br/>dispensing and invoices to their pre-dispense content
            end
            Note over RP,FS: Stock, prescription status, dispense log and invoices are all<br/>back to their state before the click, in memory and on disk.
            TX-->>HF: Result.fail("Could not save invoices.json. No changes were made - please try again.")
        else write succeeds
            BS->>EB: publish(BILLING, "Invoice INV-... issued")
            BS-->>HF: Result.ok(invoice)
            HF-->>TX: Result.ok(DispenseReceipt(outcome, invoice))
        end
    end

    alt Result is a failure
        opt failure came from validation (no exception)
            TX->>RP: rollback(snapshots) restores every participant
        end
        TX-->>HF: Result.fail(message)
        HF-->>VC: Result.fail(message)
        VC->>DD: dialog.showError(message), dialog stays open
        DD-->>P: lower the quantity for a partial dispense, restock, or reject
    else Result is ok
        TX-->>HF: Result.ok(DispenseReceipt)
        HF-->>VC: Result.ok(DispenseReceipt)
        VC->>DD: dialog.close()
        VC-->>P: overlay.success("Medication dispensed", "N item(s) handed to patient.<br/>Invoice INV-... for EGP ... The rest stays pending.")
    end
```

## 8. Extra #2 (State Diagram #2) - Prescription & Invoice Lifecycles

Two composite regions. `PrescriptionStatus` is recomputed by `Prescription.recordDispensed()` and `reject()`, with guards such as `isFullyDispensed()` and `!hasStock(requested)`. `InvoiceState` is derived on demand by `Invoice.getState()` from the decorated `getTotal()` and the recorded payments. This is why discount and insurance adjustments can settle an invoice or reopen a `PAID` one.

Source: [`uml/08-state-prescription-invoice.mmd`](uml/08-state-prescription-invoice.mmd) · PNG: [`uml/png/08-state-prescription-invoice.png`](uml/png/08-state-prescription-invoice.png)

```mermaid
%% CareFlow - State Diagram #2: Prescription & Invoice lifecycles
%% PrescriptionStatus is stored and recomputed by Prescription.recordDispensed()/reject().
%% InvoiceState is never stored: Invoice.getState() derives it from getTotal() (Decorator chain)
%% and getAmountPaid(): balance == 0 -> PAID, amountPaid > 0 -> PARTIALLY_PAID, else UNPAID.
stateDiagram-v2
    direction TB

    state "Prescription Lifecycle" as PrescriptionLifecycle {
        direction TB
        [*] --> PENDING : ConsultationService.record() [draft.prescription() not empty] / Prescription.Builder.build()

        PENDING --> PENDING : dispense() refused [!medication.hasStock(requested), e.g. stockQuantity == 0] / Result.fail + rollback
        PENDING --> PARTIALLY_DISPENSED : dispense(quantities) [some dispensedQuantity > 0 and not every item isFullyDispensed()]
        PENDING --> DISPENSED : dispense(quantities) [every item isFullyDispensed()]
        PENDING --> REJECTED : reject(reason) [isOpen() and reason not blank]

        PARTIALLY_DISPENSED --> PARTIALLY_DISPENSED : dispense(quantities) [some remainingQuantity() still > 0]
        PARTIALLY_DISPENSED --> DISPENSED : dispense(quantities) [every remainingQuantity() == 0]
        PARTIALLY_DISPENSED --> REJECTED : reject(reason) [isOpen() and reason not blank]

        DISPENSED --> [*]
        REJECTED --> [*]

        PENDING : PENDING
        PENDING : isOpen() = true
        PARTIALLY_DISPENSED : PARTIALLY_DISPENSED
        PARTIALLY_DISPENSED : isOpen() = true
        DISPENSED : DISPENSED
        DISPENSED : isOpen() = false
        REJECTED : REJECTED
        REJECTED : isOpen() = false, rejectionReason set
    }

    state "Invoice Lifecycle" as InvoiceLifecycle {
        direction TB
        [*] --> UNPAID : BillingService.issue() or createManual() [lines not empty, getTotal() > 0]
        [*] --> PAID : BillingService.issue() [getTotal() == 0, e.g. zero consultation fee]

        UNPAID --> UNPAID : applyDiscount() / applyInsurance() [new getTotal() > 0]
        UNPAID --> PARTIALLY_PAID : recordPayment(amount) [0 < amount < getBalance()] / addPayment(Payment)
        UNPAID --> PAID : recordPayment(amount) [amount == getBalance()] / addPayment(Payment)
        UNPAID --> PAID : applyDiscount() / applyInsurance() [new getTotal() == 0, e.g. 100% coverage]

        PARTIALLY_PAID --> PARTIALLY_PAID : recordPayment(amount) [amountPaid + amount < getTotal()]
        PARTIALLY_PAID --> PAID : recordPayment(amount) [amount == getBalance()]
        PARTIALLY_PAID --> PAID : applyDiscount() / applyInsurance() [new getTotal() == amountPaid]

        PAID --> PARTIALLY_PAID : applyDiscount() / applyInsurance() lowered [new getTotal() > amountPaid > 0]

        UNPAID : UNPAID
        UNPAID : amountPaid == 0, balance > 0
        PARTIALLY_PAID : PARTIALLY_PAID
        PARTIALLY_PAID : 0 < amountPaid < getTotal()
        PAID : PAID
        PAID : getBalance() == 0
    }

    note right of PrescriptionLifecycle
        Refused requests leave the status unchanged:
        quantity > remainingQuantity(), unknown line,
        all quantities 0, or a closed prescription.
        A partial dispense keeps the prescription open
        in PharmacyService.pending() until restocked.
    end note

    note right of InvoiceLifecycle
        recordPayment() refuses: state == PAID,
        amount <= 0, amount > getBalance(),
        more than 2 decimals, or no PaymentMethod.
        applyDiscount()/applyInsurance() refuse a new
        getTotal() below getAmountPaid() and any
        percentage outside 0..100.
    end note
```

## 9. Extra #3 - Layered Architecture & Design Patterns Map

The `AppContext` composition root wires four layers with strictly top-down dependencies: UI/JavaFX → services and patterns → repository and JSON persistence → domain/enums/exceptions. Each implemented pattern sits in the layer that owns it. State, Decorator and Factory Method are in the domain layer because `Appointment`, `Invoice` and `JsonCodec` import them.

Source: [`uml/09-architecture-component.mmd`](uml/09-architecture-component.mmd) · PNG: [`uml/png/09-architecture-component.png`](uml/png/09-architecture-component.png)

```mermaid
%% CareFlow - Layered Architecture & Design Patterns Map
%% Every arrow points downward and matches a real import. State, Decorator and Factory Method sit
%% in the domain layer because model.Appointment imports patterns.state, model.Invoice imports
%% patterns.decorator and repository.JsonCodec imports patterns.factory.
flowchart TB
    ROOT["Main -> CareFlowApp.start()<br/>DataStore.openFolder(~/.careflow/data)<br/>DemoDataSeeder.seedIfEmpty()<br/>new AppContext(store, clock): composition root,<br/>one instance of every service, no Singleton"]

    subgraph L1["Layer 1 - UI / JavaFX (com.careflow.ui)"]
        direction LR
        SHELL["AppShell (Navigator)<br/>LoginView, SidebarNav, Overlay toasts"]
        VIEWS["View subclasses<br/>DashboardView, PatientsView, AppointmentsView,<br/>QueueView, ConsultationView, PharmacyView,<br/>BillingView, ReportsView, DoctorsView,<br/>UsersView, SettingsView"]
        DIALOGS["Dialogs<br/>BookingDialog, CheckInDialog, DispenseDialog,<br/>InvoiceDialogs, PatientFormDialog, DoctorFormDialog"]
        VCTX["ViewContext<br/>attempt() / submit() / perform()<br/>turns Result and exceptions into UI feedback"]
        FX{{"«Observer bridge» FxEvents<br/>listener runs on the FX thread<br/>via Platform.runLater"}}
    end

    subgraph L2["Layer 2 - Service & Design Patterns (com.careflow.service, com.careflow.patterns)"]
        direction LR
        FACADE{{"«Facade» HospitalFacade<br/>bookAppointment, checkIn, callNextPatient,<br/>startConsultation, completeConsultation,<br/>dispense, adjustInvoice, patientFile"}}
        SERVICES["Services (one per area, no JavaFX)<br/>PatientService, DoctorService, DepartmentService,<br/>AppointmentService, QueueService, ConsultationService,<br/>PharmacyService, BillingService, ReportService,<br/>SettingsService, UserService, ActivityLog"]
        GUARD["«interface» AccessGuard<br/>implemented by AuthService<br/>require(Permission) throws AccessDeniedException"]
        STRATEGY{{"«Strategy» QueueOrderingStrategy<br/>PriorityFirstStrategy, ArrivalOrderStrategy,<br/>FairWaitStrategy, chosen by QueueStrategies.byKey()"}}
        OBSERVER{{"«Observer» EventBus<br/>subscribe(listener, EventTopic...)<br/>publish(HospitalEvent)"}}
    end

    subgraph L3["Layer 3 - Repository & File Persistence (com.careflow.repository)"]
        direction LR
        REPOIF["«interface» ReadOnlyRepository#lt;T#gt;<br/>«interface» Repository#lt;T#gt; (Interface Segregation)"]
        INMEM["InMemoryRepository#lt;T#gt;<br/>rows kept as JSON trees, Snapshotable"]
        JSONREPO["JsonFileRepository#lt;T#gt;<br/>write .tmp then ATOMIC_MOVE,<br/>.corrupt-timestamp backup on load errors"]
        TXM["«interface» TransactionManager<br/>SnapshotTransactionManager:<br/>snapshot all 13 repositories, restore on failure"]
        STORE["DataStore (13 repositories)<br/>JsonCodec (Gson, ISO-8601 dates)"]
        DISK[("JSON files<br/>patients.json, appointments.json, queue.json,<br/>prescriptions.json, invoices.json, ...")]
    end

    subgraph L4["Layer 4 - Domain Model / Enums / Exceptions (model, enums, exception, common)"]
        direction LR
        MODEL["Entities (Identifiable)<br/>User hierarchy, Patient, Doctor, Department,<br/>Appointment, QueueToken, Consultation,<br/>Prescription, Medication, DispenseRecord, Invoice"]
        BUILDER{{"«Builder»<br/>Consultation.Builder, Prescription.Builder,<br/>Invoice.Builder (check required parts)"}}
        STATE{{"«State» AppointmentState<br/>BookedState, CheckedInState,<br/>InProgressState, FinalState"}}
        DECORATOR{{"«Decorator» InvoiceCharge<br/>LineItemsCharge wrapped by DiscountDecorator<br/>then InsuranceCoverageDecorator (InvoicePricing)"}}
        FACTORY{{"«Factory Method» UserFactory<br/>create(Role, ...) returns the User subclass"}}
        ENUMS["Enums<br/>AppointmentStatus, QueueStatus, QueuePriority,<br/>PrescriptionStatus, InvoiceState, StockStatus,<br/>Role, Permission, PaymentMethod, LineItemType"]
        COMMON["common + exception<br/>Result#lt;T#gt;, Validation, Money, IdGenerator<br/>CareFlowException, StorageException,<br/>AccessDeniedException"]
    end

    %% ---------------- composition root wires every layer
    ROOT ==>|"creates and injects"| L1
    ROOT -.->|"constructs"| L2
    ROOT -.->|"opens"| L3

    %% ---------------- Layer 1 -> Layer 2
    SHELL --> VIEWS
    VIEWS --> DIALOGS
    VIEWS --> VCTX
    DIALOGS --> VCTX
    VCTX -->|"multi-step workflows"| FACADE
    VCTX -->|"single-area actions"| SERVICES
    VIEWS -->|"refreshOn(EventTopic...)"| FX
    FX -->|"subscribe"| OBSERVER
    VIEWS -.->|"lists strategies in Settings"| STRATEGY
    VIEWS -.->|"displays model objects"| MODEL
    VIEWS -.->|"SettingsView shows data folder"| STORE
    VCTX -.->|"catches AccessDenied / StorageException"| COMMON

    %% ---------------- inside Layer 2
    FACADE -->|"each workflow in<br/>transactions.inTransaction()"| SERVICES
    SERVICES -->|"require(Permission)"| GUARD
    SERVICES -->|"publish(topic, message)"| OBSERVER
    SERVICES -->|"QueueService orders waiting()"| STRATEGY

    %% ---------------- Layer 2 -> Layer 3
    SERVICES -->|"Repository / ReadOnlyRepository"| REPOIF
    FACADE -->|"TransactionManager"| TXM

    %% ---------------- inside Layer 3 and down to disk
    REPOIF -.->|"implemented by"| INMEM
    INMEM -->|"extended by"| JSONREPO
    TXM -->|"snapshot() / restore()"| INMEM
    STORE --> JSONREPO
    JSONREPO -->|"atomic write / load"| DISK

    %% ---------------- Layer 2 and 3 -> Layer 4
    SERVICES -->|"create, validate, return Result"| MODEL
    SERVICES -->|"build records"| BUILDER
    SERVICES -->|"UserService.create()"| FACTORY
    STORE -->|"JsonCodec.UserAdapter"| FACTORY
    INMEM -->|"stores Identifiable as JSON"| MODEL

    %% ---------------- inside Layer 4
    BUILDER --> MODEL
    FACTORY --> MODEL
    MODEL -->|"Appointment.state()"| STATE
    MODEL -->|"Invoice.charge()"| DECORATOR
    MODEL --> ENUMS
    STATE --> COMMON
    MODEL --> COMMON

    classDef pattern fill:#fef3c7,stroke:#b45309,stroke-width:2px,color:#111827
    classDef compositionRoot fill:#1e293b,stroke:#0f172a,color:#f8fafc
    classDef diskStore fill:#e0f2fe,stroke:#0369a1,color:#0f172a
    class ROOT compositionRoot
    class FX,FACADE,STRATEGY,OBSERVER,BUILDER,STATE,DECORATOR,FACTORY pattern
    class DISK diskStore
```
