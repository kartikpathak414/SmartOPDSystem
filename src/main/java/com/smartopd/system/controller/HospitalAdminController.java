
package com.smartopd.system.controller;

import com.smartopd.system.model.*;
import com.smartopd.system.repository.*;
import com.smartopd.system.service.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.security.Principal;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.time.YearMonth;
import java.time.format.TextStyle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Controller
@RequestMapping("/hospital-admin")
public class HospitalAdminController {

    private static final Logger logger =
            LoggerFactory.getLogger(HospitalAdminController.class);

    private final DoctorRepository doctorRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorService doctorService;
    private final VerificationService verificationService;
    private final VerificationDocumentRepository verificationDocumentRepository;
    private final HospitalRepository hospitalRepository;
    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicalReportRepository medicalReportRepository;

    private final RoomRepository roomRepository;
    private final BedRepository bedRepository;
    private final StaffRepository staffRepository;
    private final MedicineRepository medicineRepository;
    private final SupplierRepository supplierRepository;
    private final MedicineOrderRepository medicineOrderRepository;
    private final DoctorRoomAssignmentRepository doctorRoomAssignmentRepository;
    private final StaffAttendanceRepository staffAttendanceRepository;

    // Operational services
    private final RoomService roomService;
    private final BedService bedService;
    private final StaffService staffService;
    private final MedicineService medicineService;
    private final SupplierService supplierService;
    private final MedicineOrderService medicineOrderService;
    private final DoctorRoomAssignmentService doctorRoomAssignmentService;
    private final StaffAttendanceService staffAttendanceService;

    @Value("${smartopd.file-upload-dir}")
    private String uploadDirectory;

    public HospitalAdminController(
            DoctorRepository doctorRepository,
            DepartmentRepository departmentRepository,
            DoctorService doctorService,
            VerificationService verificationService,
            VerificationDocumentRepository verificationDocumentRepository,
            HospitalRepository hospitalRepository,
            AppointmentRepository appointmentRepository,
            PatientRepository patientRepository,
            MedicalRecordRepository medicalRecordRepository,
            PrescriptionRepository prescriptionRepository,
            MedicalReportRepository medicalReportRepository,
            RoomRepository roomRepository,
            BedRepository bedRepository,
            StaffRepository staffRepository,
            MedicineRepository medicineRepository,
            SupplierRepository supplierRepository,
            MedicineOrderRepository medicineOrderRepository,
            DoctorRoomAssignmentRepository doctorRoomAssignmentRepository,
            StaffAttendanceRepository staffAttendanceRepository,
            RoomService roomService,
            BedService bedService,
            StaffService staffService,
            MedicineService medicineService,
            SupplierService supplierService,
            MedicineOrderService medicineOrderService,
            DoctorRoomAssignmentService doctorRoomAssignmentService,
            StaffAttendanceService staffAttendanceService) {

        this.doctorRepository = doctorRepository;
        this.departmentRepository = departmentRepository;
        this.doctorService = doctorService;
        this.verificationService = verificationService;
        this.verificationDocumentRepository = verificationDocumentRepository;
        this.hospitalRepository = hospitalRepository;
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.medicalReportRepository = medicalReportRepository;

        this.roomRepository = roomRepository;
        this.bedRepository = bedRepository;
        this.staffRepository = staffRepository;
        this.medicineRepository = medicineRepository;
        this.supplierRepository = supplierRepository;
        this.medicineOrderRepository = medicineOrderRepository;
        this.doctorRoomAssignmentRepository = doctorRoomAssignmentRepository;
        this.staffAttendanceRepository = staffAttendanceRepository;

        this.roomService = roomService;
        this.bedService = bedService;
        this.staffService = staffService;
        this.medicineService = medicineService;
        this.supplierService = supplierService;
        this.medicineOrderService = medicineOrderService;
        this.doctorRoomAssignmentService = doctorRoomAssignmentService;
        this.staffAttendanceService = staffAttendanceService;
    }

    // =====================================================
    // VALIDATE HOSPITAL ADMIN
    // =====================================================

    private Doctor getApprovedAdmin(Principal principal) {

        if (principal == null) {
            throw new SecurityException("Authentication required.");
        }

        Doctor admin = doctorRepository.findByEmail(principal.getName())
                .orElseThrow(() ->
                        new RuntimeException("Hospital admin not found.")
                );

        if (!"HOSPITAL_ADMIN".equals(admin.getRole())
                || !"APPROVED".equals(admin.getStatus())
                || admin.getHospital() == null
                || !"APPROVED".equals(admin.getHospital().getStatus())) {

            throw new SecurityException(
                    "Hospital admin is not approved or has no assigned hospital."
            );
        }

        return admin;
    }

    // =====================================================
    // DASHBOARD
    // =====================================================

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {

        Doctor admin = getApprovedAdmin(principal);
        Hospital hospital = admin.getHospital();
        Long hospitalId = hospital.getId();

        LocalDate today = LocalDate.now();

        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = today.with(DayOfWeek.SUNDAY);

        YearMonth currentMonth = YearMonth.from(today);
        LocalDate monthStart = currentMonth.atDay(1);
        LocalDate monthEnd = currentMonth.atEndOfMonth();

        // Doctors
        List<Doctor> doctors = doctorRepository.findByHospital(hospital);

        List<Doctor> activeDoctors = doctors.stream()
                .filter(d -> "DOCTOR".equals(d.getRole()))
                .filter(d -> "APPROVED".equals(d.getStatus()))
                .toList();

        List<Doctor> pendingDoctors = doctors.stream()
                .filter(d -> "DOCTOR".equals(d.getRole()))
                .filter(d -> "PENDING".equals(d.getStatus()))
                .toList();

        // Appointments
        List<Appointment> todayAppointments =
                appointmentRepository.findHospitalAppointmentsForToday(
                        hospitalId, today
                );

        List<Appointment> weeklyAppointments =
                appointmentRepository.findAppointmentsByHospitalAndDateRange(
                        hospitalId, weekStart, weekEnd
                );

        List<Appointment> monthlyAppointments =
                appointmentRepository.findAppointmentsByHospitalAndDateRange(
                        hospitalId, monthStart, monthEnd
                );

        List<Appointment> upcomingAppointments =
                appointmentRepository.findUpcomingAppointmentsByHospital(
                        hospitalId, today
                );

        // Daily chart
        List<String> dailyChartLabels = new ArrayList<>();
        List<Long> dailyChartValues = new ArrayList<>();

        for (int hour = 0; hour < 24; hour++) {
            final int selectedHour = hour;

            dailyChartLabels.add(
                    String.format(Locale.ENGLISH, "%02d:00", hour)
            );

            long count = todayAppointments.stream()
                    .filter(a -> a.getAppointmentTime() != null)
                    .filter(a -> a.getAppointmentTime().getHour() == selectedHour)
                    .count();

            dailyChartValues.add(count);
        }

        // Weekly chart
        Map<LocalDate, Long> weeklyCounts = new LinkedHashMap<>();
        List<String> weeklyChartLabels = new ArrayList<>();
        List<Long> weeklyChartValues = new ArrayList<>();

        for (int i = 0; i < 7; i++) {
            LocalDate date = weekStart.plusDays(i);
            weeklyCounts.put(date, 0L);

            weeklyChartLabels.add(
                    date.getDayOfWeek().getDisplayName(
                            TextStyle.SHORT, Locale.ENGLISH
                    )
            );
        }

        for (Appointment appointment : weeklyAppointments) {
            LocalDate date = appointment.getAppointmentDate();

            if (date != null && weeklyCounts.containsKey(date)) {
                weeklyCounts.put(date, weeklyCounts.get(date) + 1);
            }
        }

        weeklyChartValues.addAll(weeklyCounts.values());

        // Monthly chart
        Map<LocalDate, Long> monthlyCounts = new LinkedHashMap<>();
        List<String> monthlyChartLabels = new ArrayList<>();
        List<Long> monthlyChartValues = new ArrayList<>();

        for (int day = 1; day <= currentMonth.lengthOfMonth(); day++) {
            LocalDate date = currentMonth.atDay(day);
            monthlyCounts.put(date, 0L);
            monthlyChartLabels.add(String.valueOf(day));
        }

        for (Appointment appointment : monthlyAppointments) {
            LocalDate date = appointment.getAppointmentDate();

            if (date != null && monthlyCounts.containsKey(date)) {
                monthlyCounts.put(date, monthlyCounts.get(date) + 1);
            }
        }

        monthlyChartValues.addAll(monthlyCounts.values());

        // Department statistics
        List<Object[]> departmentStatistics =
                appointmentRepository.getDepartmentAppointmentStatistics(hospitalId);

        List<String> departmentChartLabels = new ArrayList<>();
        List<Long> departmentChartValues = new ArrayList<>();

        for (Object[] stat : departmentStatistics) {
            departmentChartLabels.add(String.valueOf(stat[0]));
            departmentChartValues.add(((Number) stat[1]).longValue());
        }

        // Appointment status statistics
        List<Object[]> statusStatistics =
                appointmentRepository.getAppointmentStatusStatistics(hospitalId);

        List<String> statusChartLabels = new ArrayList<>();
        List<Long> statusChartValues = new ArrayList<>();

        for (Object[] stat : statusStatistics) {
            statusChartLabels.add(
                    stat[0] == null ? "Unknown" : String.valueOf(stat[0])
            );
            statusChartValues.add(((Number) stat[1]).longValue());
        }

        // Staff
        List<Staff> staffMembers = staffRepository.findByHospital(hospital);

        List<Staff> activeStaff =
                staffRepository.findByHospitalAndEmploymentStatus(
                        hospital, "ACTIVE"
                );

        long totalStaff = staffRepository.countByHospital(hospital);
        long activeStaffCount =
                staffRepository.countByHospitalAndEmploymentStatus(
                        hospital, "ACTIVE"
                );

        // Medicines
        List<Medicine> medicines = medicineRepository.findByHospital(hospital);

        List<Medicine> activeMedicines =
                medicineRepository.findByHospitalAndStatus(
                        hospital, "ACTIVE"
                );

        List<Medicine> lowStockMedicines =
                medicineRepository.findLowStockMedicines(hospital);

        long totalMedicines = medicineRepository.countByHospital(hospital);

        // Suppliers
        List<Supplier> suppliers = supplierRepository.findByHospital(hospital);

        List<Supplier> activeSuppliers =
                supplierRepository.findByHospitalAndStatus(
                        hospital, "ACTIVE"
                );

        long totalSuppliers = supplierRepository.countByHospital(hospital);

        // Medicine orders
        List<MedicineOrder> medicineOrders =
                medicineOrderRepository.findByHospital(hospital);

        List<MedicineOrder> pendingMedicineOrders =
                medicineOrderRepository.findByHospitalAndStatus(
                        hospital, "PENDING"
                );

        List<MedicineOrder> receivedMedicineOrders =
                medicineOrderRepository.findByHospitalAndStatus(
                        hospital, "RECEIVED"
                );

        long pendingMedicineOrdersCount =
                medicineOrderRepository.countByHospitalAndStatus(
                        hospital, "PENDING"
                );

        long receivedMedicineOrdersCount =
                medicineOrderRepository.countByHospitalAndStatus(
                        hospital, "RECEIVED"
                );

        // Rooms
        List<Room> rooms = roomRepository.findByHospital(hospital);

        List<Room> availableRooms =
                roomRepository.findByHospitalAndStatus(
                        hospital, "AVAILABLE"
                );

        // Beds
        List<Bed> beds = bedRepository.findByHospital(hospital);

        List<Bed> availableBeds =
                bedRepository.findByHospitalAndStatus(hospital, "AVAILABLE");

        List<Bed> occupiedBeds =
                bedRepository.findByHospitalAndStatus(hospital, "OCCUPIED");

        List<Bed> maintenanceBeds =
                bedRepository.findByHospitalAndStatus(hospital, "MAINTENANCE");

        long totalBeds = bedRepository.countByHospital(hospital);
        long availableBedsCount =
                bedRepository.countByHospitalAndStatus(hospital, "AVAILABLE");
        long occupiedBedsCount =
                bedRepository.countByHospitalAndStatus(hospital, "OCCUPIED");
        long maintenanceBedsCount =
                bedRepository.countByHospitalAndStatus(hospital, "MAINTENANCE");

        // Doctor-room assignments
        List<DoctorRoomAssignment> doctorRoomAssignments =
                doctorRoomAssignmentRepository.findByHospital(hospital);

        List<DoctorRoomAssignment> todayDoctorRoomAssignments =
                doctorRoomAssignmentRepository.findByHospitalAndAssignmentDate(
                        hospital, today
                );

        List<DoctorRoomAssignment> activeDoctorRoomAssignments =
                doctorRoomAssignmentRepository.findByHospitalAndStatus(
                        hospital, "ACTIVE"
                );

        List<DoctorRoomAssignment> activeTodayDoctorRoomAssignments =
                doctorRoomAssignmentRepository
                        .findByHospitalAndAssignmentDateAndStatus(
                                hospital, today, "ACTIVE"
                        );

        // Staff attendance
        List<StaffAttendance> staffAttendances =
                staffAttendanceRepository.findByHospital(hospital);

        List<StaffAttendance> todayStaffAttendance =
                staffAttendanceRepository.findByHospitalAndAttendanceDate(
                        hospital, today
                );

        long presentStaffCount =
                staffAttendanceRepository
                        .countByHospitalAndAttendanceDateAndStatus(
                                hospital, today, "PRESENT"
                        );

        long absentStaffCount =
                staffAttendanceRepository
                        .countByHospitalAndAttendanceDateAndStatus(
                                hospital, today, "ABSENT"
                        );

        // Your attendance service supports HALF_DAY, not LATE.
        long halfDayStaffCount =
                staffAttendanceRepository
                        .countByHospitalAndAttendanceDateAndStatus(
                                hospital, today, "HALF_DAY"
                        );

        // Basic dashboard
        model.addAttribute("admin", admin);
        model.addAttribute("hospital", hospital);
        model.addAttribute("departments",
                departmentRepository.findByHospital(hospital));

        model.addAttribute("doctors", doctors);
        model.addAttribute("activeDoctors", activeDoctors);
        model.addAttribute("pendingDoctors", pendingDoctors);

        model.addAttribute("totalPatients",
                appointmentRepository.countUniquePatientsByHospital(hospitalId));

        model.addAttribute("totalAppointments",
                appointmentRepository.countAppointmentsByHospital(hospitalId));

        model.addAttribute("todayAppointmentsCount",
                appointmentRepository.countTodayAppointmentsByHospital(
                        hospitalId, today
                ));

        model.addAttribute("activeDoctorsCount", activeDoctors.size());
        model.addAttribute("departmentCount",
                departmentRepository.findByHospital(hospital).size());

        // Appointment attributes
        model.addAttribute("todayAppointments", todayAppointments);
        model.addAttribute("upcomingAppointments", upcomingAppointments);
        model.addAttribute("dailyAppointments", todayAppointments);
        model.addAttribute("weeklyAppointments", weeklyAppointments);
        model.addAttribute("monthlyAppointments", monthlyAppointments);

        model.addAttribute("dailyAppointmentsCount", todayAppointments.size());
        model.addAttribute("weeklyAppointmentsCount", weeklyAppointments.size());
        model.addAttribute("monthlyAppointmentsCount", monthlyAppointments.size());

        // Chart attributes
        model.addAttribute("dailyChartLabels", dailyChartLabels);
        model.addAttribute("dailyChartValues", dailyChartValues);
        model.addAttribute("weeklyChartLabels", weeklyChartLabels);
        model.addAttribute("weeklyChartValues", weeklyChartValues);
        model.addAttribute("monthlyChartLabels", monthlyChartLabels);
        model.addAttribute("monthlyChartValues", monthlyChartValues);
        model.addAttribute("departmentChartLabels", departmentChartLabels);
        model.addAttribute("departmentChartValues", departmentChartValues);
        model.addAttribute("statusChartLabels", statusChartLabels);
        model.addAttribute("statusChartValues", statusChartValues);
        model.addAttribute("departmentStatistics", departmentStatistics);

        // Staff attributes
        model.addAttribute("staffMembers", staffMembers);
        model.addAttribute("activeStaff", activeStaff);
        model.addAttribute("totalStaff", totalStaff);
        model.addAttribute("activeStaffCount", activeStaffCount);

        // Medicine attributes
        model.addAttribute("medicines", medicines);
        model.addAttribute("activeMedicines", activeMedicines);
        model.addAttribute("lowStockMedicines", lowStockMedicines);
        model.addAttribute("totalMedicines", totalMedicines);
        model.addAttribute("activeMedicineCount", activeMedicines.size());
        model.addAttribute("lowStockMedicineCount", lowStockMedicines.size());

        // Supplier attributes
        model.addAttribute("suppliers", suppliers);
        model.addAttribute("activeSuppliers", activeSuppliers);
        model.addAttribute("totalSuppliers", totalSuppliers);
        model.addAttribute("activeSupplierCount", activeSuppliers.size());

        // Order attributes
        model.addAttribute("medicineOrders", medicineOrders);
        model.addAttribute("pendingMedicineOrders", pendingMedicineOrders);
        model.addAttribute("receivedMedicineOrders", receivedMedicineOrders);
        model.addAttribute("pendingMedicineOrdersCount", pendingMedicineOrdersCount);
        model.addAttribute("receivedMedicineOrdersCount", receivedMedicineOrdersCount);

        // Room attributes
        model.addAttribute("rooms", rooms);
        model.addAttribute("availableRooms", availableRooms);
        model.addAttribute("totalRooms", rooms.size());
        model.addAttribute("availableRoomsCount", availableRooms.size());

        // Bed attributes
        model.addAttribute("beds", beds);
        model.addAttribute("availableBeds", availableBeds);
        model.addAttribute("occupiedBeds", occupiedBeds);
        model.addAttribute("maintenanceBeds", maintenanceBeds);
        model.addAttribute("totalBeds", totalBeds);
        model.addAttribute("availableBedsCount", availableBedsCount);
        model.addAttribute("occupiedBedsCount", occupiedBedsCount);
        model.addAttribute("maintenanceBedsCount", maintenanceBedsCount);

        // Assignment attributes
        model.addAttribute("doctorRoomAssignments", doctorRoomAssignments);
        model.addAttribute("todayDoctorRoomAssignments", todayDoctorRoomAssignments);
        model.addAttribute("activeDoctorRoomAssignments", activeDoctorRoomAssignments);
        model.addAttribute("activeTodayDoctorRoomAssignments",
                activeTodayDoctorRoomAssignments);
        model.addAttribute("todayDoctorRoomAssignmentCount",
                todayDoctorRoomAssignments.size());

        // Attendance attributes
        model.addAttribute("staffAttendances", staffAttendances);
        model.addAttribute("todayStaffAttendance", todayStaffAttendance);
        model.addAttribute("presentStaffCount", presentStaffCount);
        model.addAttribute("absentStaffCount", absentStaffCount);
        model.addAttribute("halfDayStaffCount", halfDayStaffCount);
        model.addAttribute("todayStaffAttendanceCount",
                todayStaffAttendance.size());

        // Dropdown data for dashboard forms
        model.addAttribute("availableRoomsForAssignment", availableRooms);
        model.addAttribute("activeStaffForAttendance", activeStaff);
        model.addAttribute("activeMedicinesForOrders", activeMedicines);
        model.addAttribute("activeSuppliersForOrders", activeSuppliers);

        // Verification
        model.addAttribute("verificationDocuments",
                verificationService.getHospitalDocuments(hospitalId));

        model.addAttribute("verificationResults",
                verificationService.getHospitalResults(hospitalId));

        return "hospital-admin-dashboard";
    }

    // =====================================================
    // PATIENT DIRECTORY
    // =====================================================

    @GetMapping("/patients")
    public String patientDirectory(
            @RequestParam(required = false) String keyword,
            Principal principal,
            Model model) {

        Doctor admin = getApprovedAdmin(principal);
        Long hospitalId = admin.getHospital().getId();

        List<Patient> patients;

        if (keyword != null && !keyword.isBlank()) {
            patients = appointmentRepository.searchPatientsByHospital(
                    hospitalId, keyword.trim()
            );
        } else {
            patients = appointmentRepository.findUniquePatientsByHospital(
                    hospitalId
            );
        }

        model.addAttribute("admin", admin);
        model.addAttribute("hospital", admin.getHospital());
        model.addAttribute("patients", patients);
        model.addAttribute("keyword", keyword == null ? "" : keyword);

        return "hospital-admin-patients";
    }

    // =====================================================
    // PATIENT DETAILS
    // =====================================================

    @GetMapping("/patients/{patientId}")
    public String patientDetails(
            @PathVariable Long patientId,
            Principal principal,
            Model model) {

        Doctor admin = getApprovedAdmin(principal);
        Long hospitalId = admin.getHospital().getId();

        boolean belongsToHospital =
                appointmentRepository.patientBelongsToHospital(
                        hospitalId, patientId
                );

        if (!belongsToHospital) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Patient not found in your hospital."
            );
        }

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Patient not found."
                        )
                );

        List<Appointment> appointments =
                appointmentRepository.findPatientAppointmentsByHospital(
                        hospitalId, patientId
                );

        List<MedicalRecord> medicalRecords =
                medicalRecordRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByConsultationDateDesc(
                                patientId, hospitalId
                        );

        List<Prescription> prescriptions =
                prescriptionRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByPrescribedAtDesc(
                                patientId, hospitalId
                        );

        List<MedicalReport> medicalReports =
                medicalReportRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByUploadedAtDesc(
                                patientId, hospitalId
                        );

        model.addAttribute("admin", admin);
        model.addAttribute("hospital", admin.getHospital());
        model.addAttribute("patient", patient);
        model.addAttribute("appointments", appointments);
        model.addAttribute("medicalRecords", medicalRecords);
        model.addAttribute("prescriptions", prescriptions);
        model.addAttribute("medicalReports", medicalReports);

        return "hospital-admin-patient-details";
    }

    // =====================================================
    // UPDATE HOSPITAL PROFILE
    // =====================================================

    @PostMapping("/hospital/update")
    public String updateHospitalProfile(
            @RequestParam String name,
            @RequestParam String address,
            @RequestParam String city,
            @RequestParam String phone,
            @RequestParam String email,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);
        Hospital hospital = admin.getHospital();

        name = name.trim();
        address = address.trim();
        city = city.trim();
        phone = phone.trim();
        email = email.trim().toLowerCase(Locale.ROOT);

        if (name.isBlank() || address.isBlank()
                || city.isBlank() || phone.isBlank() || email.isBlank()) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", "All hospital profile fields are required."
            );
            return "redirect:/hospital-admin/dashboard";
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Please enter a valid hospital email address."
            );
            return "redirect:/hospital-admin/dashboard";
        }

        if (hospitalRepository.existsByEmailAndIdNot(email, hospital.getId())) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This email address is already used by another hospital."
            );
            return "redirect:/hospital-admin/dashboard";
        }

        hospital.setName(name);
        hospital.setAddress(address);
        hospital.setCity(city);
        hospital.setPhone(phone);
        hospital.setEmail(email);

        hospitalRepository.save(hospital);

        redirectAttributes.addFlashAttribute(
                "successMessage", "Hospital profile updated successfully!"
        );

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // SECURE VERIFICATION DOCUMENT VIEWING
    // =====================================================

    @GetMapping("/verification/documents/{documentId}/view")
    public ResponseEntity<Resource> viewCredential(
            @PathVariable Long documentId,
            Principal principal) {

        Doctor admin = getApprovedAdmin(principal);

        VerificationDocument document =
                verificationDocumentRepository.findById(documentId).orElse(null);

        if (document == null
                || document.getHospital() == null
                || !document.getHospital().getId()
                .equals(admin.getHospital().getId())) {

            return ResponseEntity.notFound().build();
        }

        try {
            Path uploadRoot = Paths.get(uploadDirectory)
                    .toAbsolutePath().normalize();

            Path filePath = Paths.get(document.getStoragePath())
                    .toAbsolutePath().normalize();

            if (!filePath.startsWith(uploadRoot)
                    || !Files.isRegularFile(filePath)) {
                return ResponseEntity.notFound().build();
            }

            MediaType mediaType;
            String contentType = document.getContentType();

            if ("application/pdf".equalsIgnoreCase(contentType)) {
                mediaType = MediaType.APPLICATION_PDF;
            } else if ("image/jpeg".equalsIgnoreCase(contentType)) {
                mediaType = MediaType.IMAGE_JPEG;
            } else if ("image/png".equalsIgnoreCase(contentType)) {
                mediaType = MediaType.IMAGE_PNG;
            } else {
                return ResponseEntity.status(
                        HttpStatus.UNSUPPORTED_MEDIA_TYPE
                ).build();
            }

            Resource resource = new FileSystemResource(filePath);

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.inline()
                                    .filename(document.getOriginalFileName())
                                    .build().toString()
                    )
                    .header("X-Content-Type-Options", "nosniff")
                    .cacheControl(CacheControl.noStore())
                    .body(resource);

        } catch (Exception e) {
            logger.error(
                    "Unable to open verification document ID {}", documentId, e
            );
            return ResponseEntity.notFound().build();
        }
    }

    // =====================================================
    // ADD DOCTOR PAGE
    // =====================================================

    @GetMapping("/doctors/add")
    public String addDoctorPage(Principal principal, Model model) {

        Doctor admin = getApprovedAdmin(principal);

        model.addAttribute(
                "departments",
                departmentRepository.findByHospital(admin.getHospital())
        );

        return "hospital-admin-add-doctor";
    }

    // =====================================================
    // REGISTER DOCTOR
    // =====================================================

    @PostMapping("/doctors/add")
    public String addDoctor(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam Long departmentId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            doctorService.registerDoctorForHospitalAdmin(
                    fullName, email, password,
                    admin.getHospital(), departmentId
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Doctor registered successfully! Credential verification is pending."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
            return "redirect:/hospital-admin/doctors/add";
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // APPROVE DOCTOR
    // =====================================================

    @PostMapping("/doctors/{doctorId}/approve")
    public String approveDoctor(
            @PathVariable Long doctorId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        Doctor doctor = doctorRepository.findByIdAndHospital(
                doctorId, admin.getHospital()
        ).orElseThrow(() ->
                new RuntimeException("Doctor not found in your hospital.")
        );

        if (!"DOCTOR".equals(doctor.getRole())
                || !"PENDING".equals(doctor.getStatus())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", "This doctor cannot be approved."
            );
            return "redirect:/hospital-admin/dashboard";
        }

        doctor.setStatus("APPROVED");
        doctorRepository.save(doctor);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Doctor account approved. This does not itself certify medical credentials."
        );

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // REJECT DOCTOR
    // =====================================================

    @PostMapping("/doctors/{doctorId}/reject")
    public String rejectDoctor(
            @PathVariable Long doctorId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        Doctor doctor = doctorRepository.findByIdAndHospital(
                doctorId, admin.getHospital()
        ).orElseThrow(() ->
                new RuntimeException("Doctor not found in your hospital.")
        );

        if (!"DOCTOR".equals(doctor.getRole())
                || !"PENDING".equals(doctor.getStatus())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", "This doctor cannot be rejected."
            );
            return "redirect:/hospital-admin/dashboard";
        }

        doctor.setStatus("REJECTED");
        doctorRepository.save(doctor);

        redirectAttributes.addFlashAttribute(
                "successMessage", "Doctor account rejected successfully."
        );

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // STAFF MANAGEMENT
    // =====================================================

    @PostMapping("/staff/add")
    public String addStaff(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam(required = false) String phone,
            @RequestParam String designation,
            @RequestParam(required = false) String departmentName,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) LocalDate joiningDate,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            staffService.addStaff(
                    fullName, email, phone, designation,
                    departmentName, gender, joiningDate,
                    admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Staff member added successfully."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/staff/{staffId}/status")
    public String updateStaffStatus(
            @PathVariable Long staffId,
            @RequestParam String status,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            staffService.updateEmploymentStatus(
                    staffId, status, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Staff employment status updated."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // STAFF ATTENDANCE
    // =====================================================

    @PostMapping("/attendance/add")
    public String markAttendance(
            @RequestParam Long staffId,
            @RequestParam LocalDate attendanceDate,
            @RequestParam(required = false) LocalTime checkInTime,
            @RequestParam(required = false) LocalTime checkOutTime,
            @RequestParam String status,
            @RequestParam(required = false) String shift,
            @RequestParam(required = false) String remarks,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            staffAttendanceService.markAttendance(
                    staffId, attendanceDate, checkInTime, checkOutTime,
                    status.toUpperCase(Locale.ROOT), shift, remarks,
                    admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Staff attendance recorded successfully."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/attendance/{attendanceId}/checkout")
    public String recordStaffCheckout(
            @PathVariable Long attendanceId,
            @RequestParam LocalTime checkOutTime,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            staffAttendanceService.recordCheckOut(
                    attendanceId, checkOutTime, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Staff check-out recorded."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // ROOM MANAGEMENT
    // =====================================================

    @PostMapping("/rooms/add")
    public String addRoom(
            @RequestParam String roomNumber,
            @RequestParam(required = false) String roomName,
            @RequestParam String roomType,
            @RequestParam Integer capacity,
            @RequestParam(required = false) String floor,
            @RequestParam(required = false) Long departmentId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            roomService.addRoom(
                    roomNumber, roomName, roomType, capacity,
                    floor, departmentId, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Room added successfully."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/rooms/{roomId}/status")
    public String updateRoomStatus(
            @PathVariable Long roomId,
            @RequestParam String status,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            roomService.updateRoomStatus(
                    roomId, status.toUpperCase(Locale.ROOT),
                    admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Room status updated."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // BED MANAGEMENT
    // =====================================================

    @PostMapping("/beds/add")
    public String addBed(
            @RequestParam String bedNumber,
            @RequestParam(required = false) String bedType,
            @RequestParam Long roomId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            bedService.addBed(
                    bedNumber, bedType, roomId, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Bed added successfully."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/beds/{bedId}/status")
    public String updateBedStatus(
            @PathVariable Long bedId,
            @RequestParam String status,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            bedService.updateBedStatus(
                    bedId, status.toUpperCase(Locale.ROOT),
                    admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Bed status updated."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // DOCTOR ROOM ALLOCATION
    // =====================================================

    @PostMapping("/doctor-room-assignments/add")
    public String assignDoctorToRoom(
            @RequestParam Long doctorId,
            @RequestParam Long roomId,
            @RequestParam LocalDate assignmentDate,
            @RequestParam LocalTime startTime,
            @RequestParam LocalTime endTime,
            @RequestParam(required = false) String shift,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            doctorRoomAssignmentService.assignDoctorToRoom(
                    doctorId, roomId, assignmentDate,
                    startTime, endTime, shift, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Doctor assigned to room successfully."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/doctor-room-assignments/{assignmentId}/cancel")
    public String cancelDoctorRoomAssignment(
            @PathVariable Long assignmentId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            doctorRoomAssignmentService.cancelAssignment(
                    assignmentId, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Doctor room assignment cancelled."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // MEDICINE INVENTORY
    // =====================================================

    @PostMapping("/medicines/add")
    public String addMedicine(
            @RequestParam String medicineName,
            @RequestParam String medicineCode,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String manufacturer,
            @RequestParam(required = false) String batchNumber,
            @RequestParam(required = false) LocalDate expiryDate,
            @RequestParam(defaultValue = "0") Integer availableQuantity,
            @RequestParam(defaultValue = "10") Integer reorderLevel,
            @RequestParam(defaultValue = "0") BigDecimal purchasePrice,
            @RequestParam(defaultValue = "0") BigDecimal sellingPrice,
            @RequestParam(required = false) String unit,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            medicineService.addMedicine(
                    medicineName, medicineCode, category, manufacturer,
                    batchNumber, expiryDate, availableQuantity, reorderLevel,
                    purchasePrice, sellingPrice, unit, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Medicine added to inventory."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/medicines/{medicineId}/stock")
    public String updateMedicineStock(
            @PathVariable Long medicineId,
            @RequestParam Integer newQuantity,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            medicineService.updateStock(
                    medicineId, newQuantity, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Medicine stock quantity updated."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // SUPPLIER MANAGEMENT
    // =====================================================

    @PostMapping("/suppliers/add")
    public String addSupplier(
            @RequestParam String supplierName,
            @RequestParam String supplierCode,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String address,
            @RequestParam(required = false) String contactPerson,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            supplierService.addSupplier(
                    supplierName, supplierCode, email, phone,
                    address, contactPerson, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Supplier added successfully."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/suppliers/{supplierId}/status")
    public String updateSupplierStatus(
            @PathVariable Long supplierId,
            @RequestParam String status,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            supplierService.updateSupplierStatus(
                    supplierId, status.toUpperCase(Locale.ROOT),
                    admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Supplier status updated."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    // =====================================================
    // MEDICINE RESTOCKING / ORDERS
    // =====================================================

    @PostMapping("/medicine-orders/add")
    public String createMedicineOrder(
            @RequestParam Long medicineId,
            @RequestParam Long supplierId,
            @RequestParam Integer orderedQuantity,
            @RequestParam LocalDate expectedDeliveryDate,
            @RequestParam(required = false) String notes,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            medicineOrderService.createOrder(
                    medicineId, supplierId, orderedQuantity,
                    expectedDeliveryDate, notes, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Medicine order created. Stock will increase after delivery is received."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/medicine-orders/{orderId}/receive")
    public String receiveMedicineOrder(
            @PathVariable Long orderId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            medicineOrderService.receiveOrder(
                    orderId, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Delivery received. Medicine inventory has been updated."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }

    @PostMapping("/medicine-orders/{orderId}/cancel")
    public String cancelMedicineOrder(
            @PathVariable Long orderId,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        Doctor admin = getApprovedAdmin(principal);

        try {
            medicineOrderService.cancelOrder(
                    orderId, admin.getHospital()
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Medicine order cancelled."
            );

        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage()
            );
        }

        return "redirect:/hospital-admin/dashboard";
    }
}
