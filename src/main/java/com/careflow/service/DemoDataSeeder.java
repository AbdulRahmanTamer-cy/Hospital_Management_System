package com.careflow.service;

import com.careflow.common.Money;
import com.careflow.enums.ActivityCategory;
import com.careflow.enums.Gender;
import com.careflow.enums.LineItemType;
import com.careflow.enums.PaymentMethod;
import com.careflow.enums.QueuePriority;
import com.careflow.enums.QueueStatus;
import com.careflow.enums.Role;
import com.careflow.model.ActivityEntry;
import com.careflow.model.Appointment;
import com.careflow.model.Consultation;
import com.careflow.model.Department;
import com.careflow.model.DispenseRecord;
import com.careflow.model.Doctor;
import com.careflow.model.Invoice;
import com.careflow.model.InvoiceLine;
import com.careflow.model.Medication;
import com.careflow.model.Patient;
import com.careflow.model.PatientDetails;
import com.careflow.model.Payment;
import com.careflow.model.Prescription;
import com.careflow.model.PrescriptionItem;
import com.careflow.model.QueueToken;
import com.careflow.model.SystemSettings;
import com.careflow.model.User;
import com.careflow.model.VitalSigns;
import com.careflow.model.WorkingHours;
import com.careflow.patterns.factory.UserFactory;
import com.careflow.repository.DataStore;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;

/**
 * Fills an empty data store with realistic demo data so that every screen looks alive on first
 * launch: two weeks of history, a live queue for today (relative to the current time) and
 * bookings for the coming week.
 *
 * <p>Writes go straight to the repositories in bulk; this is a data load, not a user action.</p>
 */
public final class DemoDataSeeder {

    private final DataStore data;
    private final Random random = new Random(20_261_218);
    private final PasswordHasher hasher = new PasswordHasher();
    private final LocalDateTime now;
    private final LocalDate today;

    private final List<Department> departments = new ArrayList<>();
    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Patient> patients = new ArrayList<>();
    private final Map<String, Medication> medications = new LinkedHashMap<>();
    private final List<Appointment> appointments = new ArrayList<>();
    private final List<QueueToken> tokens = new ArrayList<>();
    private final List<Consultation> consultations = new ArrayList<>();
    private final List<Prescription> prescriptions = new ArrayList<>();
    private final List<DispenseRecord> dispenses = new ArrayList<>();
    private final List<Invoice> invoices = new ArrayList<>();
    private final List<ActivityEntry> activity = new ArrayList<>();
    private final Map<String, String> departmentKeyOfDoctor = new HashMap<>();
    /** Appointments already given to each patient, per day ("P-1001@2026-12-18"). */
    private final Map<String, List<Appointment>> patientDay = new HashMap<>();

    private int nextAppointment = 10001;
    private int nextConsultation = 5001;
    private int nextPrescription = 3001;
    private int nextInvoice = 2001;
    private int nextPayment = 1;
    private int nextDispense = 1;
    private int nextToken = 1;

    private DemoDataSeeder(DataStore data, Clock clock) {
        this.data = data;
        this.now = LocalDateTime.now(clock).withSecond(0).withNano(0);
        this.today = now.toLocalDate();
    }

    /** Seeds demo data only when the store has never been used. */
    public static boolean seedIfEmpty(DataStore data, Clock clock) {
        if (!data.isEmpty()) {
            return false;
        }
        new DemoDataSeeder(data, clock).seed();
        return true;
    }

    private void seed() {
        seedDepartments();
        seedDoctors();
        seedMedications();
        seedPatients();
        for (int offset = 14; offset >= 1; offset--) {
            seedPastDay(today.minusDays(offset));
        }
        seedToday();
        for (int offset = 1; offset <= 7; offset++) {
            seedFutureDay(today.plusDays(offset));
        }

        data.settings.save(new SystemSettings());
        data.users.saveAll(users());
        data.departments.saveAll(departments);
        data.doctors.saveAll(doctors);
        data.medications.saveAll(medications.values());
        data.patients.saveAll(patients);
        data.appointments.saveAll(appointments);
        data.queueTokens.saveAll(tokens);
        data.consultations.saveAll(consultations);
        data.prescriptions.saveAll(prescriptions);
        data.dispenseRecords.saveAll(dispenses);
        data.invoices.saveAll(invoices);
        data.activity.saveAll(recentActivity());
    }

    // =================================================================== directory

    private void seedDepartments() {
        department("cardio", "Cardiology", "Heart and blood vessel conditions");
        department("peds", "Pediatrics", "Care for infants, children and teenagers");
        department("derm", "Dermatology", "Skin, hair and nail conditions");
        department("neuro", "Neurology", "Brain, spine and nervous system");
        department("ortho", "Orthopedics", "Bones, joints and muscles");
        department("gp", "General Medicine", "First contact care and chronic disease follow-up");
        department("dental", "Dentistry", "Oral health and dental procedures");
    }

    private final Map<String, Department> departmentByKey = new HashMap<>();

    private void department(String key, String name, String description) {
        Department department = new Department(String.format("DEP-%02d", departments.size() + 1), name, description);
        departments.add(department);
        departmentByKey.put(key, department);
    }

    private void seedDoctors() {
        doctor("Dr. Karim Mansour", "cardio", "Interventional cardiology", "800", 30,
                hours("09:00", "16:00", MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY));
        doctor("Dr. Laila Farouk", "peds", "General pediatrics", "450", 20,
                hours("10:00", "18:00", SATURDAY, SUNDAY, MONDAY, TUESDAY, WEDNESDAY, THURSDAY));
        doctor("Dr. Omar Haddad", "derm", "Clinical dermatology", "500", 20,
                hours("11:00", "19:00", MONDAY, WEDNESDAY, FRIDAY, SATURDAY));
        doctor("Dr. Nour El-Sayed", "neuro", "Headache and epilepsy", "900", 30,
                hours("09:00", "15:00", SUNDAY, MONDAY, TUESDAY, WEDNESDAY, THURSDAY));
        doctor("Dr. Youssef Adel", "ortho", "Sports injuries", "700", 30,
                hours("08:00", "14:00", MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY));
        doctor("Dr. Sara Khalil", "gp", "Family medicine", "300", 15,
                hours("08:00", "20:00", DayOfWeek.values()));
        doctor("Dr. Hany Ibrahim", "gp", "Internal medicine", "350", 15,
                hours("12:00", "22:00", FRIDAY, SATURDAY, SUNDAY, TUESDAY));
        doctor("Dr. Mariam Tawfik", "dental", "Restorative dentistry", "600", 30,
                hours("10:00", "18:00", SATURDAY, SUNDAY, MONDAY, TUESDAY, WEDNESDAY));
        doctor("Dr. Ahmed Samir", "cardio", "Heart failure clinic", "750", 30,
                hours("14:00", "21:00", SATURDAY, SUNDAY, TUESDAY, THURSDAY, FRIDAY));
        doctor("Dr. Rania Mostafa", "peds", "Neonatology", "500", 20,
                hours("09:00", "17:00", WEDNESDAY, FRIDAY, SATURDAY));
        Doctor retired = doctor("Dr. Tarek Nabil", "neuro", "Neurophysiology", "850", 30,
                hours("09:00", "13:00", MONDAY, WEDNESDAY));
        retired.setActive(false);
    }

    private Doctor doctor(String name, String departmentKey, String specialty, String fee, int slot,
                          List<WorkingHours> schedule) {
        Doctor doctor = new Doctor("D-" + (101 + doctors.size()), name, departmentByKey.get(departmentKey).getId(), specialty);
        doctor.setConsultationFee(Money.of(fee));
        doctor.setSlotMinutes(slot);
        doctor.setSchedule(schedule);
        String first = name.replace("Dr. ", "").split(" ")[0].toLowerCase();
        doctor.setPhone("+20 2 2735 " + (4100 + doctors.size()));
        doctor.setEmail(first + "@careflow.health");
        doctors.add(doctor);
        departmentKeyOfDoctor.put(doctor.getId(), departmentKey);
        return doctor;
    }

    private static List<WorkingHours> hours(String start, String end, DayOfWeek... days) {
        List<WorkingHours> schedule = new ArrayList<>();
        for (DayOfWeek day : days) {
            schedule.add(new WorkingHours(day, LocalTime.parse(start), LocalTime.parse(end)));
        }
        return schedule;
    }

    private List<User> users() {
        List<User> users = new ArrayList<>();
        users.add(user(Role.ADMINISTRATOR, "admin", "Amira Hassan", "admin123", null));
        users.add(user(Role.RECEPTIONIST, "reception", "Nada Saleh", "reception123", null));
        users.add(user(Role.PHARMACIST, "pharmacist", "Mostafa Ali", "pharma123", null));
        users.add(user(Role.ACCOUNTANT, "accountant", "Heba Fathy", "account123", null));
        for (Doctor doctor : doctors) {
            String first = doctor.getFullName().replace("Dr. ", "").split(" ")[0].toLowerCase();
            users.add(user(Role.DOCTOR, "dr." + first, doctor.getFullName(), "doctor123", doctor.getId()));
        }
        return users;
    }

    private User user(Role role, String username, String fullName, String password, String doctorId) {
        User user = UserFactory.create(role, String.format("U-%03d", userCounter++), username, fullName, doctorId);
        PasswordHasher.Hashed hashed = hasher.hash(password);
        user.setPassword(hashed.hash(), hashed.salt());
        user.setActive(!"dr.tarek".equals(username));
        return user;
    }

    private int userCounter = 1;

    // =================================================================== pharmacy

    private void seedMedications() {
        medication("amox", "Amoxicillin", "Capsule", "500 mg", 240, 60, "4.50");
        medication("amoxSyrup", "Amoxicillin", "Syrup", "250 mg/5 ml", 18, 20, "65.00");
        medication("para", "Paracetamol", "Tablet", "500 mg", 900, 150, "1.20");
        medication("ibu", "Ibuprofen", "Tablet", "400 mg", 420, 100, "2.10");
        medication("omep", "Omeprazole", "Capsule", "20 mg", 310, 80, "3.40");
        medication("metf", "Metformin", "Tablet", "500 mg", 520, 120, "1.80");
        medication("ator", "Atorvastatin", "Tablet", "20 mg", 75, 80, "6.75");
        medication("amlo", "Amlodipine", "Tablet", "5 mg", 260, 70, "2.90");
        medication("lisi", "Lisinopril", "Tablet", "10 mg", 190, 60, "3.10");
        medication("salb", "Salbutamol", "Inhaler", "100 mcg", 9, 15, "95.00");
        medication("ceti", "Cetirizine", "Tablet", "10 mg", 330, 80, "1.60");
        medication("azit", "Azithromycin", "Tablet", "250 mg", 140, 40, "12.50");
        medication("pred", "Prednisolone", "Tablet", "5 mg", 0, 50, "2.40");
        medication("insu", "Insulin glargine", "Pen", "100 IU/ml", 22, 10, "480.00");
        medication("hydro", "Hydrocortisone", "Cream", "1%", 64, 20, "38.00");
        medication("vitd", "Vitamin D3", "Capsule", "1000 IU", 600, 100, "1.10");
        medication("aspi", "Aspirin", "Tablet", "81 mg", 700, 150, "0.60");
        medication("clop", "Clopidogrel", "Tablet", "75 mg", 160, 50, "7.20");
        medication("diclo", "Diclofenac", "Gel", "1%", 48, 15, "42.00");
        medication("ondan", "Ondansetron", "Tablet", "4 mg", 0, 30, "8.90");
        medication("ors", "Oral rehydration salts", "Sachet", "20.5 g", 130, 40, "6.00");
        medication("chlorhex", "Chlorhexidine", "Mouthwash", "0.12%", 35, 12, "55.00");
    }

    private void medication(String key, String name, String form, String strength, int stock, int threshold, String price) {
        String id = String.format("MED-%03d", medications.size() + 1);
        medications.put(key, new Medication(id, name, form, strength, stock, threshold, Money.of(price)));
    }

    // =================================================================== patients

    private static final String[][] PATIENT_NAMES = {
            {"Mona Hassan", "F"}, {"Omar Abdallah", "M"}, {"Salma Adel", "F"}, {"Ali Mostafa", "M"},
            {"Yasmin Fouad", "F"}, {"Mohamed Tarek", "M"}, {"Dina Sherif", "F"}, {"Khaled Youssef", "M"},
            {"Rana Mahmoud", "F"}, {"Mahmoud Saeed", "M"}, {"Habiba Nasser", "F"}, {"Hassan Ezzat", "M"},
            {"Farida Kamal", "F"}, {"Amr Selim", "M"}, {"Noha Gamal", "F"}, {"Tamer Wahba", "M"},
            {"Aya Ramadan", "F"}, {"Sherif Lotfy", "M"}, {"Malak Hosny", "F"}, {"Ibrahim Nour", "M"},
            {"Jana Wael", "F"}, {"Mostafa Galal", "M"}, {"Reem Saad", "F"}, {"Yehia Shawky", "M"},
            {"Lina Barakat", "F"}, {"Adham Ragab", "M"}, {"Hoda Zaki", "F"}, {"Ziad Emad", "M"},
            {"Mariam Lotfy", "F"}, {"Seif Ashraf", "M"}, {"Nadine Aziz", "F"}, {"Karim Hegazy", "M"},
            {"Sherine Fawzy", "F"}, {"Hesham Badr", "M"}, {"Amal Rizk", "F"}, {"Walid Sami", "M"},
            {"Doaa Helmy", "F"}, {"Ayman Rashed", "M"}, {"Zeinab Morsi", "F"}, {"Fady Girgis", "M"},
            {"Nour Hamdy", "F"}, {"Bassem Naguib", "M"}, {"Laila Osman", "F"}, {"Youssef Kamel", "M"}};

    private static final String[] STREETS = {"Tahrir St", "El Nasr Rd", "Abbas El Akkad St", "Gameat El Dowal St",
            "Mohandessin Sq", "Makram Ebeid St", "26th of July St", "El Merghany St", "Port Said St", "El Haram St"};
    private static final String[] DISTRICTS = {"Dokki, Giza", "Nasr City, Cairo", "Heliopolis, Cairo", "Maadi, Cairo",
            "Zamalek, Cairo", "Mohandessin, Giza", "6th of October, Giza", "New Cairo, Cairo", "Sheikh Zayed, Giza"};
    private static final String[] ALLERGIES = {"Penicillin", "Aspirin", "Ibuprofen", "Sulfonamides", "Latex",
            "Peanuts", "Amoxicillin", "Shellfish"};
    private static final String[] BLOOD_TYPES = {"O+", "A+", "B+", "AB+", "O-", "A-", "B-"};
    private static final String[] CONTACT_NAMES = {"Ahmed", "Fatma", "Mohamed", "Samar", "Hossam", "Nevine", "Sameh", "Eman"};

    private final List<Patient> children = new ArrayList<>();
    private final List<Patient> adults = new ArrayList<>();

    private void seedPatients() {
        Set<String> phones = new HashSet<>();
        for (int i = 0; i < PATIENT_NAMES.length; i++) {
            String name = PATIENT_NAMES[i][0];
            boolean child = i % 6 == 4;
            int age = child ? 2 + random.nextInt(13) : 18 + random.nextInt(68);
            LocalDate born = today.minusYears(age).minusDays(random.nextInt(365));
            String phone;
            do {
                phone = String.format("+20 1%d %04d %04d", random.nextInt(3), random.nextInt(10_000), random.nextInt(10_000));
            } while (!phones.add(phone));
            List<String> allergies = random.nextDouble() < 0.3
                    ? List.of(ALLERGIES[random.nextInt(ALLERGIES.length)]) : List.of();
            String lastName = name.split(" ")[1];
            PatientDetails details = new PatientDetails(name, phone,
                    name.toLowerCase().replace(' ', '.') + "@mail.com",
                    (1 + random.nextInt(120)) + " " + STREETS[random.nextInt(STREETS.length)] + ", "
                            + DISTRICTS[random.nextInt(DISTRICTS.length)],
                    born, "F".equals(PATIENT_NAMES[i][1]) ? Gender.FEMALE : Gender.MALE,
                    BLOOD_TYPES[random.nextInt(BLOOD_TYPES.length)], allergies,
                    CONTACT_NAMES[random.nextInt(CONTACT_NAMES.length)] + " " + lastName,
                    String.format("+20 1%d %04d %04d", random.nextInt(3), random.nextInt(10_000), random.nextInt(10_000)));
            // the last nine patients registered this week, the rest over the past three months
            int daysAgo = i >= PATIENT_NAMES.length - 9 ? random.nextInt(Math.max(1, today.getDayOfWeek().getValue())) : 15 + random.nextInt(80);
            LocalDateTime registered = today.minusDays(daysAgo).atTime(8 + random.nextInt(9), random.nextInt(60));
            if (registered.isAfter(now)) {
                registered = now.minusMinutes(30 + random.nextInt(60));
            }
            Patient patient = new Patient(String.format("P-%d", 1001 + i), details, registered);
            patients.add(patient);
            (child ? children : adults).add(patient);
            if (daysAgo <= 2) {
                activity(registered, ActivityCategory.PATIENT, "Registered " + name + " (" + patient.getId() + ")", "Nada Saleh");
            }
        }
    }

    // =================================================================== clinical cases

    private record ClinicalCase(String symptoms, String diagnosis, List<String> medicationKeys, List<String> tests) {
    }

    private static final Map<String, List<ClinicalCase>> CASES = Map.of(
            "cardio", List.of(
                    new ClinicalCase("Headaches, high home BP readings", "Essential hypertension", List.of("amlo", "lisi"), List.of("Electrocardiogram (ECG)", "Kidney function tests")),
                    new ClinicalCase("Chest tightness on exertion", "Stable angina", List.of("aspi", "ator"), List.of("Electrocardiogram (ECG)", "Lipid profile")),
                    new ClinicalCase("Irregular heartbeat, fatigue", "Atrial fibrillation", List.of("clop"), List.of("Electrocardiogram (ECG)")),
                    new ClinicalCase("Routine follow-up, high cholesterol", "Hyperlipidemia", List.of("ator"), List.of("Lipid profile"))),
            "peds", List.of(
                    new ClinicalCase("Ear pain and fever for 2 days", "Acute otitis media", List.of("amoxSyrup", "para"), List.of()),
                    new ClinicalCase("Runny nose, mild cough", "Viral upper respiratory infection", List.of("para"), List.of()),
                    new ClinicalCase("Vomiting and diarrhoea", "Acute gastroenteritis", List.of("ors", "ondan"), List.of("Urinalysis")),
                    new ClinicalCase("Wheezing at night", "Mild asthma exacerbation", List.of("salb"), List.of())),
            "derm", List.of(
                    new ClinicalCase("Itchy dry patches on elbows", "Atopic dermatitis", List.of("hydro", "ceti"), List.of()),
                    new ClinicalCase("Facial pimples for months", "Acne vulgaris", List.of("azit"), List.of()),
                    new ClinicalCase("Red rash after new detergent", "Contact dermatitis", List.of("hydro"), List.of()),
                    new ClinicalCase("Scaly plaques on scalp", "Psoriasis", List.of("hydro", "vitd"), List.of("Liver function tests"))),
            "neuro", List.of(
                    new ClinicalCase("Throbbing one-sided headache, nausea", "Migraine without aura", List.of("ibu", "ondan"), List.of()),
                    new ClinicalCase("Pressure-like headache in the evening", "Tension-type headache", List.of("para"), List.of()),
                    new ClinicalCase("Tingling in both feet", "Peripheral neuropathy", List.of("vitd"), List.of("HbA1c", "Blood glucose (fasting)")),
                    new ClinicalCase("Dizziness when turning in bed", "Benign positional vertigo", List.of(), List.of("MRI scan"))),
            "ortho", List.of(
                    new ClinicalCase("Lower back pain after lifting", "Lumbar strain", List.of("ibu", "diclo"), List.of()),
                    new ClinicalCase("Knee pain on stairs", "Knee osteoarthritis", List.of("para", "diclo"), List.of("Chest X-ray")),
                    new ClinicalCase("Twisted ankle playing football", "Ankle sprain", List.of("ibu"), List.of()),
                    new ClinicalCase("Shoulder pain lifting the arm", "Rotator cuff tendinopathy", List.of("diclo"), List.of("Ultrasound"))),
            "gp", List.of(
                    new ClinicalCase("Sore throat and fever", "Acute pharyngitis", List.of("amox", "para"), List.of("Complete blood count (CBC)")),
                    new ClinicalCase("Diabetes check-up", "Type 2 diabetes follow-up", List.of("metf"), List.of("HbA1c", "Blood glucose (fasting)")),
                    new ClinicalCase("Fever, body aches, cough", "Seasonal influenza", List.of("para", "ceti"), List.of()),
                    new ClinicalCase("Burning on urination", "Urinary tract infection", List.of("azit"), List.of("Urinalysis")),
                    new ClinicalCase("Tiredness and pale skin", "Iron deficiency anaemia", List.of("vitd"), List.of("Complete blood count (CBC)")),
                    new ClinicalCase("Heartburn after meals", "Gastro-oesophageal reflux", List.of("omep"), List.of())),
            "dental", List.of(
                    new ClinicalCase("Toothache when eating sweets", "Dental caries", List.of("para"), List.of()),
                    new ClinicalCase("Bleeding gums when brushing", "Gingivitis", List.of("chlorhex"), List.of()),
                    new ClinicalCase("Sensitivity to cold drinks", "Dentine hypersensitivity", List.of(), List.of()),
                    new ClinicalCase("Six-monthly check-up", "Routine dental examination", List.of(), List.of())));

    private static final String[] FREQUENCIES = {"Once daily", "Twice daily", "Three times daily", "Every 8 hours", "As needed"};

    // =================================================================== appointments

    private void seedPastDay(LocalDate day) {
        for (Doctor doctor : workingDoctors(day)) {
            List<LocalTime> slots = pickSlots(doctor, day, 3 + random.nextInt(4));
            for (LocalTime slot : slots) {
                Appointment appointment = newAppointment(doctor, day, slot);
                if (appointment == null) {
                    continue;
                }
                double roll = random.nextDouble();
                LocalDateTime start = LocalDateTime.of(day, slot);
                if (roll < 0.80) {
                    appointment.checkIn(start.minusMinutes(5 + random.nextInt(20)));
                    appointment.start();
                    appointment.complete(start.plusMinutes(doctor.getSlotMinutes()));
                    completeVisit(appointment, doctor, start.plusMinutes(doctor.getSlotMinutes()), day.isBefore(today.minusDays(2)));
                } else if (roll < 0.90) {
                    appointment.cancel("Patient requested cancellation");
                } else {
                    appointment.markNoShow();
                }
            }
        }
    }

    /**
     * Today's clinic, consistent with the queue: every appointment that is checked in or in
     * progress gets a matching active queue token issued today, tokens are numbered in check-in
     * order, and no patient holds more than one active token at a time.
     */
    private void seedToday() {
        record Visit(Appointment appointment, Doctor doctor) {
        }
        List<Visit> completed = new ArrayList<>();
        Map<Doctor, List<Appointment>> waitingCandidates = new LinkedHashMap<>();

        // 1. book today's appointments and decide what happened to each one
        for (Doctor doctor : workingDoctors(today)) {
            List<LocalTime> all = allSlots(doctor, today);
            List<LocalTime> past = all.stream()
                    .filter(s -> !LocalDateTime.of(today, s).plusMinutes(doctor.getSlotMinutes()).isAfter(now)).toList();
            List<LocalTime> upcoming = all.stream().filter(s -> LocalDateTime.of(today, s).isAfter(now)).toList();
            List<Appointment> candidates = new ArrayList<>();

            List<LocalTime> pastChosen = sample(past, Math.min(past.size(), 2 + random.nextInt(4)));
            for (int i = 0; i < pastChosen.size(); i++) {
                Appointment appointment = newAppointment(doctor, today, pastChosen.get(i));
                if (appointment == null) {
                    continue;
                }
                boolean runningLate = upcoming.isEmpty() && i >= pastChosen.size() - 2;
                if (runningLate) {
                    candidates.add(appointment);
                } else if (random.nextDouble() < 0.88) {
                    completed.add(new Visit(appointment, doctor));
                } else {
                    appointment.markNoShow();
                }
            }

            List<LocalTime> upcomingChosen = sample(upcoming.stream().limit(10).toList(), Math.min(upcoming.size(), 2 + random.nextInt(4)));
            for (int i = 0; i < upcomingChosen.size(); i++) {
                Appointment appointment = newAppointment(doctor, today, upcomingChosen.get(i));
                if (appointment != null && i < 2 && candidates.size() < 3) {
                    candidates.add(appointment); // arrived early and is waiting
                }
            }
            waitingCandidates.put(doctor, candidates);
        }

        // 2. visits already finished today, replayed in time order so a patient seen by two
        //    doctors never holds two active tokens at once
        List<QueueToken> todaysTokens = new ArrayList<>();
        Map<String, LocalDateTime> patientFreeFrom = new HashMap<>();
        completed.sort(Comparator.comparing(v -> v.appointment().startsAt()));
        for (Visit visit : completed) {
            Appointment appointment = visit.appointment();
            LocalDateTime start = appointment.startsAt();
            LocalDateTime arrived = latest(start.minusMinutes(5 + random.nextInt(15)),
                    patientFreeFrom.get(appointment.getPatientId()), today.atStartOfDay());
            LocalDateTime finished = start.plusMinutes(visit.doctor().getSlotMinutes());
            appointment.checkIn(arrived);
            appointment.start();
            appointment.complete(finished);
            completeVisit(appointment, visit.doctor(), finished, false);
            QueueToken token = token(appointment, QueuePriority.NORMAL, arrived);
            token.call(start);
            token.beginConsultation();
            token.finish(QueueStatus.DONE, finished);
            todaysTokens.add(token);
            patientFreeFrom.put(appointment.getPatientId(), finished);
        }

        // 3. the live queue: patients waiting now, and one already with a doctor
        boolean inConsultationAssigned = false;
        boolean urgentAssigned = false;
        Set<String> queuedPatients = new HashSet<>();
        for (Map.Entry<Doctor, List<Appointment>> entry : waitingCandidates.entrySet()) {
            Doctor doctor = entry.getKey();
            List<Appointment> seated = new ArrayList<>();
            for (Appointment appointment : entry.getValue()) {
                String patientId = appointment.getPatientId();
                LocalDateTime earliest = latest(patientFreeFrom.get(patientId), today.atStartOfDay());
                if (queuedPatients.contains(patientId) || earliest.isAfter(now)) {
                    continue; // already in another queue: this appointment stays booked
                }
                LocalDateTime arrived = arrivalBetween(earliest, now);
                appointment.checkIn(arrived);
                queuedPatients.add(patientId);
                seated.add(appointment);
            }
            for (int i = 0; i < seated.size(); i++) {
                Appointment appointment = seated.get(i);
                LocalDateTime arrived = appointment.getCheckedInAt();
                QueuePriority priority = randomPriority();
                if (!urgentAssigned && "gp".equals(departmentKeyOfDoctor.get(doctor.getId())) && !doctor.getFullName().contains("Sara")) {
                    priority = QueuePriority.URGENT;
                    urgentAssigned = true;
                }
                QueueToken token = token(appointment, priority, arrived);
                if (!inConsultationAssigned && i == 0 && !doctor.getFullName().contains("Sara") && seated.size() > 1) {
                    token.call(latest(now.minusMinutes(3), arrived));
                    token.beginConsultation();
                    appointment.start();
                    inConsultationAssigned = true;
                }
                todaysTokens.add(token);
            }
        }

        todaysTokens.sort(Comparator.comparing(QueueToken::getCheckedInAt));
        for (QueueToken token : todaysTokens) {
            QueueToken numbered = renumber(token);
            tokens.add(numbered);
            if (numbered.getStatus().isActive()) {
                activity(numbered.getCheckedInAt(), ActivityCategory.QUEUE, patientName(numbered.getPatientId())
                        + " checked in as " + numbered.getTokenNumber(), "Nada Saleh");
            }
        }
    }

    /**
     * When a patient who is waiting now arrived: usually 4-48 minutes ago, but never before
     * {@code earliest} (midnight, or the end of their previous visit today).
     */
    private LocalDateTime arrivalBetween(LocalDateTime earliest, LocalDateTime latest) {
        long span = Duration.between(earliest, latest).toMinutes();
        if (span <= 0) {
            return latest;
        }
        long back = 4 + random.nextInt(45);
        if (back > span) {
            back = 1 + random.nextInt((int) Math.min(span, Integer.MAX_VALUE));
        }
        return latest.minusMinutes(back);
    }

    /** The latest of the given times, ignoring nulls. */
    private static LocalDateTime latest(LocalDateTime first, LocalDateTime... others) {
        LocalDateTime result = first;
        for (LocalDateTime other : others) {
            if (other != null && (result == null || other.isAfter(result))) {
                result = other;
            }
        }
        return result;
    }

    private void seedFutureDay(LocalDate day) {
        for (Doctor doctor : workingDoctors(day)) {
            for (LocalTime slot : pickSlots(doctor, day, 1 + random.nextInt(4))) {
                Appointment appointment = newAppointment(doctor, day, slot);
                if (appointment != null && day.equals(today.plusDays(1))) {
                    activity(appointment.getCreatedAt(), ActivityCategory.APPOINTMENT, "Booked "
                            + patientName(appointment.getPatientId()) + " with " + doctor.getFullName(), "Nada Saleh");
                }
            }
        }
    }

    private List<Doctor> workingDoctors(LocalDate day) {
        return doctors.stream().filter(d -> d.isActive() && d.hoursOn(day).isPresent()).toList();
    }

    private List<LocalTime> allSlots(Doctor doctor, LocalDate day) {
        WorkingHours hours = doctor.hoursOn(day).orElseThrow();
        List<LocalTime> slots = new ArrayList<>();
        for (LocalTime t = hours.start(); !t.plusMinutes(doctor.getSlotMinutes()).isAfter(hours.end()); t = t.plusMinutes(doctor.getSlotMinutes())) {
            slots.add(t);
        }
        return slots;
    }

    private List<LocalTime> pickSlots(Doctor doctor, LocalDate day, int count) {
        return sample(allSlots(doctor, day), count);
    }

    private <T extends Comparable<T>> List<T> sample(List<T> source, int count) {
        List<T> copy = new ArrayList<>(source);
        Collections.shuffle(copy, random);
        List<T> chosen = new ArrayList<>(copy.subList(0, Math.min(count, copy.size())));
        Collections.sort(chosen);
        return chosen;
    }

    /**
     * Creates a booked appointment, or {@code null} if no free patient could be found. A patient
     * never gets two appointments with the same doctor on one day, nor two that overlap in time.
     */
    private Appointment newAppointment(Doctor doctor, LocalDate day, LocalTime slot) {
        boolean pediatric = "peds".equals(departmentKeyOfDoctor.get(doctor.getId()));
        List<Patient> pool = new ArrayList<>(pediatric ? children : (random.nextDouble() < 0.1 ? children : adults));
        Collections.shuffle(pool, random);
        LocalTime end = slot.plusMinutes(doctor.getSlotMinutes());
        for (Patient patient : pool) {
            List<Appointment> sameDay = patientDay.computeIfAbsent(patient.getId() + "@" + day, k -> new ArrayList<>());
            boolean free = sameDay.stream().noneMatch(a -> a.getDoctorId().equals(doctor.getId()) || a.overlaps(day, slot, end));
            if (free) {
                ClinicalCase clinicalCase = randomCase(doctor);
                LocalDateTime created = LocalDateTime.of(day.minusDays(1 + random.nextInt(10)), LocalTime.of(9 + random.nextInt(8), random.nextInt(4) * 15));
                if (created.isAfter(now)) {
                    created = now.minusHours(2);
                }
                Appointment appointment = new Appointment("APT-" + nextAppointment++, patient.getId(), doctor.getId(), day,
                        slot, end, clinicalCase.symptoms(), created);
                appointments.add(appointment);
                sameDay.add(appointment);
                return appointment;
            }
        }
        return null;
    }

    private ClinicalCase randomCase(Doctor doctor) {
        List<ClinicalCase> cases = CASES.get(departmentKeyOfDoctor.get(doctor.getId()));
        return cases.get(random.nextInt(cases.size()));
    }

    private QueuePriority randomPriority() {
        double roll = random.nextDouble();
        return roll < 0.7 ? QueuePriority.NORMAL : roll < 0.92 ? QueuePriority.HIGH : QueuePriority.URGENT;
    }

    private QueueToken token(Appointment appointment, QueuePriority priority, LocalDateTime arrived) {
        return new QueueToken("tmp-" + nextToken++, "", appointment.getId(),
                appointment.getPatientId(), appointment.getDoctorId(), priority, arrived);
    }

    private int todayTokenCounter = 1;

    /**
     * Token ids and numbers follow check-in order ({@code A-001}, {@code A-002}, ...), so they are
     * assigned once all of today's tokens exist. The token's progress is replayed onto the copy.
     */
    private QueueToken renumber(QueueToken token) {
        int sequence = todayTokenCounter++;
        QueueToken numbered = new QueueToken(String.format("Q-%05d", sequence), String.format("A-%03d", sequence),
                token.getAppointmentId(), token.getPatientId(), token.getDoctorId(), token.getPriority(),
                token.getCheckedInAt());
        QueueStatus status = token.getStatus();
        if (status != QueueStatus.WAITING) {
            if (token.getCalledAt() != null) {
                numbered.call(token.getCalledAt());
            }
            if (status == QueueStatus.IN_CONSULTATION || status == QueueStatus.DONE) {
                numbered.beginConsultation();
            }
            if (!status.isActive()) {
                numbered.finish(status, token.getFinishedAt());
            }
        }
        return numbered;
    }

    // =================================================================== visits & billing

    private void completeVisit(Appointment appointment, Doctor doctor, LocalDateTime completedAt, boolean older) {
        Patient patient = patients.stream().filter(p -> p.getId().equals(appointment.getPatientId())).findFirst().orElseThrow();
        ClinicalCase clinicalCase = CASES.get(departmentKeyOfDoctor.get(doctor.getId())).stream()
                .filter(c -> c.symptoms().equals(appointment.getReason())).findFirst().orElse(randomCase(doctor));
        String consultationId = "C-" + nextConsultation++;

        Prescription prescription = null;
        List<Medication> chosen = clinicalCase.medicationKeys().stream().map(medications::get)
                .filter(m -> patient.getAllergies().stream().noneMatch(a -> a.equalsIgnoreCase(m.getName())))
                .toList();
        if (!chosen.isEmpty() && random.nextDouble() < 0.8) {
            Prescription.Builder builder = Prescription.builder("RX-" + nextPrescription++, patient.getId(), doctor.getId())
                    .consultation(consultationId)
                    .createdAt(completedAt);
            for (Medication medication : chosen) {
                int days = 5 + random.nextInt(10);
                String frequency = FREQUENCIES[random.nextInt(FREQUENCIES.length)];
                int quantity = isUnitDose(medication) ? days * (frequency.startsWith("Three") || frequency.startsWith("Every") ? 3 : frequency.startsWith("Twice") ? 2 : 1) : 1;
                builder.item(new PrescriptionItem(medication.getId(), medication.getDisplayName(),
                        isUnitDose(medication) ? "1 " + medication.getForm().toLowerCase() : "Apply as directed",
                        frequency, days, quantity, random.nextBoolean() ? "After meals" : "With water"));
            }
            prescription = builder.build();
            prescriptions.add(prescription);
        }

        List<String> tests = random.nextDouble() < 0.45 ? clinicalCase.tests() : List.of();
        Consultation consultation = Consultation.builder(consultationId, appointment.getId(), patient.getId(), doctor.getId())
                .symptoms(clinicalCase.symptoms())
                .vitals(randomVitals(patient))
                .diagnosis(clinicalCase.diagnosis())
                .notes("Advised rest and hydration. Review in two weeks if symptoms persist.")
                .requestTests(tests)
                .prescription(prescription == null ? null : prescription.getId())
                .completedAt(completedAt)
                .build();
        consultations.add(consultation);
        activity(completedAt, ActivityCategory.CLINICAL, doctor.getFullName() + " completed a consultation with "
                + patient.getFullName() + " - " + clinicalCase.diagnosis(), doctor.getFullName());

        List<InvoiceLine> lines = new ArrayList<>();
        lines.add(new InvoiceLine(LineItemType.CONSULTATION, "Consultation - " + doctor.getFullName(), 1, doctor.getConsultationFee()));
        tests.forEach(t -> lines.add(new InvoiceLine(LineItemType.TEST, t, 1, MedicalTest.byName(t).orElseThrow().price())));
        Invoice visitInvoice = Invoice.builder("INV-" + nextInvoice++, patient.getId())
                .title("Visit with " + doctor.getFullName())
                .consultation(consultationId)
                .lines(lines)
                .createdAt(completedAt)
                .build();
        if (random.nextDouble() < 0.12) {
            visitInvoice.setInsurance(BigDecimal.valueOf(50), "AXA Egypt");
        } else if (random.nextDouble() < 0.1) {
            visitInvoice.setDiscountPercent(BigDecimal.TEN);
        }
        settle(visitInvoice, completedAt.plusMinutes(10), older ? 0.85 : 0.6);
        invoices.add(visitInvoice);

        if (prescription != null && (older || random.nextDouble() < 0.5)) {
            dispenseAll(prescription, completedAt.plusMinutes(25), older);
        }
    }

    private static boolean isUnitDose(Medication medication) {
        return List.of("Tablet", "Capsule", "Sachet").contains(medication.getForm());
    }

    private VitalSigns randomVitals(Patient patient) {
        boolean child = patient.getAge(today) < 16;
        int systolic = child ? 95 + random.nextInt(20) : 110 + random.nextInt(45);
        int diastolic = child ? 55 + random.nextInt(15) : 70 + random.nextInt(25);
        return new VitalSigns(systolic + "/" + diastolic, (child ? 85 : 62) + random.nextInt(30),
                Math.round((36.4 + random.nextDouble() * 1.8) * 10) / 10.0, 94 + random.nextInt(6));
    }

    /** Records payments: mostly settled, sometimes partially paid or still open. */
    private void settle(Invoice invoice, LocalDateTime when, double fullPaymentChance) {
        LocalDateTime paidAt = when.isAfter(now) ? now : when;
        double roll = random.nextDouble();
        PaymentMethod method = random.nextDouble() < 0.55 ? PaymentMethod.CASH
                : random.nextBoolean() ? PaymentMethod.CARD : PaymentMethod.INSURANCE;
        if (roll < fullPaymentChance) {
            pay(invoice, invoice.getTotal(), method, paidAt);
        } else if (roll < fullPaymentChance + 0.15) {
            pay(invoice, Money.normalize(invoice.getTotal().divide(BigDecimal.valueOf(2))), method, paidAt);
        }
    }

    private void pay(Invoice invoice, BigDecimal amount, PaymentMethod method, LocalDateTime at) {
        if (amount.signum() <= 0) {
            return;
        }
        invoice.addPayment(new Payment(String.format("PAY-%05d", nextPayment++), amount, method, at, "Heba Fathy", ""));
        activity(at, ActivityCategory.BILLING, "Received " + Money.format(amount) + " (" + method.label().toLowerCase()
                + ") for " + invoice.getId(), "Heba Fathy");
    }

    private void dispenseAll(Prescription prescription, LocalDateTime at, boolean older) {
        LocalDateTime when = at.isAfter(now) ? now : at;
        List<InvoiceLine> lines = new ArrayList<>();
        List<PrescriptionItem> items = prescription.getItems();
        for (int i = 0; i < items.size(); i++) {
            PrescriptionItem item = items.get(i);
            Medication medication = medications.values().stream()
                    .filter(m -> m.getId().equals(item.getMedicationId())).findFirst().orElseThrow();
            if (medication.getStockQuantity() == 0 && !older) {
                continue; // out of stock today: leave this line pending
            }
            prescription.recordDispensed(i, item.getQuantity());
            dispenses.add(new DispenseRecord(String.format("DSP-%05d", nextDispense++), prescription.getId(),
                    prescription.getPatientId(), medication.getId(), medication.getDisplayName(), item.getQuantity(),
                    medication.getUnitPrice(), "Mostafa Ali", when));
            lines.add(new InvoiceLine(LineItemType.MEDICATION, medication.getDisplayName(), item.getQuantity(), medication.getUnitPrice()));
        }
        if (lines.isEmpty()) {
            return;
        }
        activity(when, ActivityCategory.PHARMACY, "Dispensed " + lines.size() + " item(s) for " + prescription.getId(), "Mostafa Ali");
        Invoice invoice = Invoice.builder("INV-" + nextInvoice++, prescription.getPatientId())
                .title("Pharmacy - " + prescription.getId())
                .consultation(prescription.getConsultationId())
                .lines(lines)
                .createdAt(when)
                .build();
        settle(invoice, when.plusMinutes(2), 0.9);
        invoices.add(invoice);
    }

    // =================================================================== activity feed

    private void activity(LocalDateTime at, ActivityCategory category, String message, String actor) {
        activity.add(new ActivityEntry("", at, category, message, actor));
    }

    /** Keeps the last two days of generated events for the dashboard feed. */
    private List<ActivityEntry> recentActivity() {
        LocalDateTime cutoff = now.minusDays(2);
        List<ActivityEntry> recent = activity.stream()
                .filter(e -> e.timestamp().isAfter(cutoff) && !e.timestamp().isAfter(now))
                .sorted(Comparator.comparing(ActivityEntry::timestamp))
                .toList();
        List<ActivityEntry> numbered = new ArrayList<>();
        for (int i = 0; i < recent.size(); i++) {
            ActivityEntry e = recent.get(i);
            numbered.add(new ActivityEntry(String.format("ACT-%06d", i + 1), e.timestamp(), e.category(), e.message(), e.actor()));
        }
        numbered.add(new ActivityEntry(String.format("ACT-%06d", numbered.size() + 1), now, ActivityCategory.SYSTEM,
                "Demo data loaded - welcome to CareFlow", "System"));
        return numbered;
    }

    private String patientName(String patientId) {
        return patients.stream().filter(p -> p.getId().equals(patientId)).map(Patient::getFullName).findFirst().orElse(patientId);
    }
}
