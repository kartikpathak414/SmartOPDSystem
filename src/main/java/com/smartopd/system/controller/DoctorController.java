
package com.smartopd.system.controller;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.QueueToken;
import com.smartopd.system.model.VerificationDocument;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.MedicalRecord;
import com.smartopd.system.model.Prescription;
import com.smartopd.system.model.MedicalReport;

import com.smartopd.system.repository.DoctorRepository;
import com.smartopd.system.repository.QueueTokenRepository;
import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.repository.MedicalRecordRepository;
import com.smartopd.system.repository.PrescriptionRepository;
import com.smartopd.system.repository.MedicalReportRepository;

import com.smartopd.system.service.QueueTokenService;
import com.smartopd.system.service.VerificationService;
import com.smartopd.system.service.MedicalRecordService;
import com.smartopd.system.service.PrescriptionService;
import com.smartopd.system.service.MedicalReportService;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/doctor")
public class DoctorController {

    private final QueueTokenService queueTokenService;
    private final DoctorRepository doctorRepository;
    private final QueueTokenRepository queueTokenRepository;
    private final VerificationService verificationService;

    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicalReportRepository medicalReportRepository;

    private final MedicalRecordService medicalRecordService;
    private final PrescriptionService prescriptionService;
    private final MedicalReportService medicalReportService;

    public DoctorController(
            QueueTokenService queueTokenService,
            DoctorRepository doctorRepository,
            QueueTokenRepository queueTokenRepository,
            VerificationService verificationService,
            AppointmentRepository appointmentRepository,
            MedicalRecordRepository medicalRecordRepository,
            PrescriptionRepository prescriptionRepository,
            MedicalReportRepository medicalReportRepository,
            MedicalRecordService medicalRecordService,
            PrescriptionService prescriptionService,
            MedicalReportService medicalReportService) {

        this.queueTokenService = queueTokenService;
        this.doctorRepository = doctorRepository;
        this.queueTokenRepository = queueTokenRepository;
        this.verificationService = verificationService;

        this.appointmentRepository = appointmentRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.medicalReportRepository = medicalReportRepository;

        this.medicalRecordService = medicalRecordService;
        this.prescriptionService = prescriptionService;
        this.medicalReportService = medicalReportService;
    }

    // =====================================================
    // DOCTOR AUTHENTICATION AND ACCESS
    // =====================================================

    private Doctor getLoggedInDoctor(Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new RuntimeException("Please log in first.");
        }

        Doctor doctor = doctorRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Doctor account not found."));

        if (!"DOCTOR".equals(doctor.getRole())) {
            throw new RuntimeException("Invalid doctor account.");
        }

        String status = doctor.getStatus();

        if (!"PENDING".equals(status) && !"APPROVED".equals(status)) {
            throw new RuntimeException(
                    "Your doctor account is not eligible to access this page.");
        }

        Hospital hospital = doctor.getHospital();

        if (hospital != null
                && !"APPROVED".equals(hospital.getStatus())) {
            throw new RuntimeException(
                    "Your hospital is not approved yet.");
        }

        return doctor;
    }

    private Doctor getApprovedDoctor(Authentication authentication) {

        Doctor doctor = getLoggedInDoctor(authentication);

        if (!"APPROVED".equals(doctor.getStatus())) {
            throw new RuntimeException(
                    "Your account is pending approval. Queue access is unavailable.");
        }

        return doctor;
    }

    private Doctor getDoctorWithApprovedHospital(
            Authentication authentication) {

        Doctor doctor = getApprovedDoctor(authentication);

        if (doctor.getHospital() == null
                || doctor.getHospital().getId() == null) {
            throw new RuntimeException(
                    "You are not assigned to a hospital.");
        }

        if (!"APPROVED".equals(doctor.getHospital().getStatus())) {
            throw new RuntimeException(
                    "Your hospital is not approved.");
        }

        return doctor;
    }

    // =====================================================
    // COMMON HOSPITAL PATIENT LOOKUP
    // =====================================================

    private Patient getHospitalPatient(Long hospitalId, Long patientId) {

        boolean belongsToHospital =
                appointmentRepository.patientBelongsToHospital(
                        hospitalId, patientId);

        if (!belongsToHospital) {
            throw new RuntimeException(
                    "Patient not found in your hospital.");
        }

        return appointmentRepository
                .findUniquePatientsByHospital(hospitalId)
                .stream()
                .filter(p -> p.getId().equals(patientId))
                .findFirst()
                .orElseThrow(() ->
                        new RuntimeException("Patient not found."));
    }

    // =====================================================
    // DOCTOR DASHBOARD
    // =====================================================

    @GetMapping("/dashboard")
    public String doctorDashboard(
            Authentication authentication,
            Model model) {

        Doctor doctor = getLoggedInDoctor(authentication);

        Department department = doctor.getDepartment();

        model.addAttribute("doctor", doctor);
        model.addAttribute("selectedDepartment", department);

        if ("APPROVED".equals(doctor.getStatus())
                && department != null
                && doctor.getHospital() != null
                && "APPROVED".equals(doctor.getHospital().getStatus())) {

            model.addAttribute("departments", List.of(department));

            model.addAttribute(
                    "waitingTokens",
                    queueTokenRepository
                            .findByDepartmentAndStatusOrderByCreatedAtAsc(
                                    department, "WAITING")
            );

            model.addAttribute(
                    "currentToken",
                    queueTokenRepository
                            .findFirstByDepartmentAndStatusOrderByCreatedAtAsc(
                                    department, "IN_PROGRESS")
                            .orElse(null)
            );

        } else {

            model.addAttribute("departments", List.of());
            model.addAttribute("waitingTokens", List.of());
            model.addAttribute("currentToken", null);
        }

        List<VerificationDocument> documents =
                verificationService.getDoctorDocuments(doctor.getId());

        model.addAttribute("verificationDocuments", documents);

        return "doctor-dashboard";
    }

    // =====================================================
    // DOCTOR PATIENT DIRECTORY
    // =====================================================

    @GetMapping("/patients")
    public String patientDirectory(
            Authentication authentication,
            @RequestParam(name = "keyword", required = false) String keyword,
            Model model) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        List<Patient> patients;

        if (keyword != null && !keyword.trim().isEmpty()) {

            patients = appointmentRepository.searchPatientsByHospital(
                    hospitalId,
                    keyword.trim()
            );

        } else {

            patients = appointmentRepository.findUniquePatientsByHospital(
                    hospitalId
            );
        }

        model.addAttribute("doctor", doctor);
        model.addAttribute("patients", patients);
        model.addAttribute("keyword", keyword);

        return "doctor-patients";
    }

    // =====================================================
    // DOCTOR PATIENT DETAILS
    // =====================================================

    @GetMapping("/patients/{patientId}")
    public String patientDetails(
            @PathVariable Long patientId,
            Authentication authentication,
            Model model) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        Patient patient = getHospitalPatient(hospitalId, patientId);

        model.addAttribute(
                "appointments",
                appointmentRepository.findPatientAppointmentsByHospital(
                        hospitalId, patientId)
        );

        List<MedicalRecord> medicalRecords =
                medicalRecordRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByConsultationDateDesc(
                                patientId, hospitalId);

        List<Prescription> prescriptions =
                prescriptionRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByPrescribedAtDesc(
                                patientId, hospitalId);

        List<MedicalReport> medicalReports =
                medicalReportRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByUploadedAtDesc(
                                patientId, hospitalId);

        model.addAttribute("doctor", doctor);
        model.addAttribute("patient", patient);
        model.addAttribute("medicalRecords", medicalRecords);
        model.addAttribute("prescriptions", prescriptions);
        model.addAttribute("medicalReports", medicalReports);

        return "doctor-patient-details";
    }

    // =====================================================
    // CREATE MEDICAL RECORD - SHOW FORM
    // =====================================================

    @GetMapping("/patients/{patientId}/medical-records/new")
    public String showMedicalRecordForm(
            @PathVariable Long patientId,
            Authentication authentication,
            Model model) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        Patient patient = getHospitalPatient(hospitalId, patientId);

        List<QueueToken> eligibleTokens =
                appointmentRepository
                        .findPatientAppointmentsByHospital(
                                hospitalId,
                                patientId
                        )
                        .stream()
                        .filter(Appointment::isCheckedIn)
                        .map(appointment ->
                                queueTokenRepository.findByAppointment(appointment))
                        .flatMap(java.util.Optional::stream)
                        .filter(token ->
                                "IN_PROGRESS".equals(token.getStatus()))
                        .filter(token ->
                                token.getPatient() != null
                                        && token.getPatient().getId().equals(patientId))
                        .toList();

        model.addAttribute("doctor", doctor);
        model.addAttribute("patient", patient);
        model.addAttribute("eligibleTokens", eligibleTokens);

        return "doctor-medical-record-form";
    }

    // =====================================================
    // CREATE MEDICAL RECORD - SAVE FORM
    // =====================================================

    @PostMapping("/patients/{patientId}/medical-records")
    public String createMedicalRecord(
            @PathVariable Long patientId,
            Authentication authentication,
            @RequestParam Long appointmentId,
            @RequestParam String symptoms,
            @RequestParam String diagnosis,
            @RequestParam(required = false) String clinicalNotes,
            @RequestParam(required = false) String allergies,
            @RequestParam(required = false) String medicalHistory,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getDoctorWithApprovedHospital(authentication);

            Long hospitalId = doctor.getHospital().getId();

            Patient patient = getHospitalPatient(hospitalId, patientId);

            Appointment appointment = appointmentRepository
                    .findById(appointmentId)
                    .orElseThrow(() ->
                            new RuntimeException("Appointment not found."));

            medicalRecordService.createMedicalRecord(
                    doctor,
                    patient,
                    appointment,
                    symptoms,
                    diagnosis,
                    clinicalNotes,
                    allergies,
                    medicalHistory
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Medical record created successfully."
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to create medical record."
                            : e.getMessage()
            );
        }

        return "redirect:/doctor/patients/" + patientId;
    }

    // =====================================================
    // E-PRESCRIPTION - SHOW FORM
    // =====================================================

    @GetMapping("/patients/{patientId}/prescriptions/new")
    public String showPrescriptionForm(
            @PathVariable Long patientId,
            Authentication authentication,
            Model model) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        Patient patient = getHospitalPatient(hospitalId, patientId);

        List<MedicalRecord> eligibleRecords =
                medicalRecordRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByConsultationDateDesc(
                                patientId, hospitalId);

        model.addAttribute("doctor", doctor);
        model.addAttribute("patient", patient);
        model.addAttribute("medicalRecords", eligibleRecords);

        return "doctor-prescription-form";
    }

    // =====================================================
    // E-PRESCRIPTION - SAVE MULTIPLE MEDICINES
    // =====================================================

    @PostMapping("/patients/{patientId}/prescriptions")
    public String createPrescription(
            @PathVariable Long patientId,
            Authentication authentication,
            @RequestParam Long medicalRecordId,
            @RequestParam(name = "medicineName", required = false)
            List<String> medicineNames,
            @RequestParam(name = "dosage", required = false)
            List<String> dosages,
            @RequestParam(name = "frequency", required = false)
            List<String> frequencies,
            @RequestParam(name = "duration", required = false)
            List<String> durations,
            @RequestParam(name = "instructions", required = false)
            List<String> medicineInstructions,
            @RequestParam(required = false) String diagnosis,
            @RequestParam(required = false) String clinicalNotes,
            @RequestParam(required = false) String recommendedTests,
            @RequestParam(required = false) String advice,
            @RequestParam(required = false) LocalDate followUpDate,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getDoctorWithApprovedHospital(authentication);

            Long hospitalId = doctor.getHospital().getId();

            Patient patient = getHospitalPatient(hospitalId, patientId);

            prescriptionService.createPrescription(
                    doctor,
                    patient,
                    medicalRecordId,
                    medicineNames,
                    dosages,
                    frequencies,
                    durations,
                    medicineInstructions,
                    diagnosis,
                    clinicalNotes,
                    recommendedTests,
                    advice,
                    followUpDate
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "E-prescription created successfully."
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to create e-prescription."
                            : e.getMessage()
            );
        }

        return "redirect:/doctor/patients/" + patientId;
    }

    // =====================================================
    // MEDICAL REPORT - SHOW UPLOAD FORM
    // =====================================================

    @GetMapping("/patients/{patientId}/reports/new")
    public String showMedicalReportForm(
            @PathVariable Long patientId,
            Authentication authentication,
            Model model) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        Patient patient = getHospitalPatient(hospitalId, patientId);

        List<MedicalRecord> medicalRecords =
                medicalRecordRepository
                        .findByPatientIdAndDoctorHospitalIdOrderByConsultationDateDesc(
                                patientId, hospitalId);

        model.addAttribute("doctor", doctor);
        model.addAttribute("patient", patient);
        model.addAttribute("medicalRecords", medicalRecords);

        return "doctor-medical-report-form";
    }

    // =====================================================
    // MEDICAL REPORT - UPLOAD AND SAVE
    // =====================================================

    @PostMapping("/patients/{patientId}/reports")
    public String uploadMedicalReport(
            @PathVariable Long patientId,
            Authentication authentication,
            @RequestParam String reportName,
            @RequestParam String reportType,
            @RequestParam(required = false) String description,
            @RequestParam LocalDate reportDate,
            @RequestParam(required = false) Long medicalRecordId,
            @RequestParam("file") MultipartFile file,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getDoctorWithApprovedHospital(authentication);

            Long hospitalId = doctor.getHospital().getId();

            Patient patient = getHospitalPatient(hospitalId, patientId);

            MedicalRecord medicalRecord = null;

            if (medicalRecordId != null) {

                medicalRecord = medicalRecordRepository
                        .findByIdAndPatientIdAndDoctorHospitalId(
                                medicalRecordId,
                                patientId,
                                hospitalId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Medical record not found in your hospital."));
            }

            medicalReportService.uploadReport(
                    patient,
                    doctor,
                    medicalRecord,
                    reportName,
                    reportType,
                    description,
                    reportDate,
                    file
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Medical report uploaded successfully."
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to upload medical report."
                            : e.getMessage()
            );
        }

        return "redirect:/doctor/patients/" + patientId;
    }

    // =====================================================
    // SECURE PRINTABLE E-PRESCRIPTION
    // =====================================================

    @GetMapping("/prescriptions/{prescriptionId}/print")
    public String printPrescription(
            @PathVariable Long prescriptionId,
            Authentication authentication,
            Model model) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        Prescription prescription = prescriptionRepository
                .findById(prescriptionId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Prescription not found."
                        ));

        // Verify prescribing doctor's hospital.
        if (prescription.getDoctor() == null
                || prescription.getDoctor().getHospital() == null
                || !hospitalId.equals(
                prescription.getDoctor().getHospital().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Prescription not found in your hospital."
            );
        }

        // Verify patient belongs to the same hospital.
        if (prescription.getPatient() == null
                || !appointmentRepository.patientBelongsToHospital(
                hospitalId,
                prescription.getPatient().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Patient not found in your hospital."
            );
        }

        model.addAttribute("prescription", prescription);
        model.addAttribute("doctor", doctor);
        model.addAttribute("hospital", doctor.getHospital());

        return "doctor-prescription-print";
    }

    // =====================================================
    // SECURE MEDICAL REPORT VIEWING
    // =====================================================

    @GetMapping("/reports/{reportId}/view")
    public ResponseEntity<Resource> viewMedicalReport(
            @PathVariable Long reportId,
            Authentication authentication) {

        Doctor doctor = getDoctorWithApprovedHospital(authentication);

        Long hospitalId = doctor.getHospital().getId();

        try {

            MedicalReport report =
                    medicalReportService.getAuthorizedReport(
                            reportId,
                            hospitalId
                    );

            Resource resource =
                    medicalReportService.loadReportFile(
                            reportId,
                            hospitalId
                    );

            String contentType = report.getContentType();

            MediaType mediaType = MediaType.parseMediaType(contentType);

            if (!MediaType.APPLICATION_PDF.equals(mediaType)
                    && !MediaType.IMAGE_JPEG.equals(mediaType)
                    && !MediaType.IMAGE_PNG.equals(mediaType)) {

                throw new IllegalStateException(
                        "Unsupported report content type.");
            }

            String fileName = "medical-report-" + reportId;

            ContentDisposition disposition =
                    ContentDisposition.inline()
                            .filename(fileName, StandardCharsets.UTF_8)
                            .build();

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .cacheControl(CacheControl.noStore())
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            disposition.toString()
                    )
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);

        } catch (Exception e) {

            if (e instanceof ResponseStatusException responseStatusException) {
                throw responseStatusException;
            }

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Medical report not found or unavailable."
            );
        }
    }

    // =====================================================
    // EXISTING CREDENTIAL UPLOAD
    // =====================================================

    @PostMapping("/upload-credential")
    public String uploadCredential(
            Authentication authentication,
            @RequestParam String documentType,
            @RequestParam("file") MultipartFile file,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getLoggedInDoctor(authentication);

            verificationService.uploadDoctorDocument(
                    doctor,
                    documentType,
                    file
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Credential uploaded successfully. Status: PENDING review."
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to upload credential."
                            : e.getMessage()
            );
        }

        return "redirect:/doctor/dashboard";
    }

    // =====================================================
    // CALL NEXT PATIENT
    // =====================================================

    @PostMapping("/call-next")
    public String callNext(
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getApprovedDoctor(authentication);

            if (doctor.getDepartment() == null
                    || doctor.getHospital() == null) {

                throw new IllegalStateException(
                        "Hospital department assignment is required for queue management.");
            }

            queueTokenService.callNextPatient(
                    doctor.getDepartment().getId(),
                    doctor
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Next patient called and assigned to you successfully!"
            );

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "error", e.getMessage());
        }

        return "redirect:/doctor/dashboard";
    }

    // =====================================================
    // COMPLETE CONSULTATION
    // =====================================================

    @PostMapping("/complete")
    public String complete(
            Authentication authentication,
            @RequestParam Long tokenId,
            RedirectAttributes redirectAttributes) {

        try {

            Doctor doctor = getApprovedDoctor(authentication);

            if (doctor.getDepartment() == null) {
                throw new IllegalStateException(
                        "No department is assigned to your account.");
            }

            queueTokenService.completePatient(tokenId, doctor);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Patient consultation completed successfully!"
            );

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "error", e.getMessage());
        }

        return "redirect:/doctor/dashboard";
    }

    // =====================================================
    // SKIP PATIENT
    // =====================================================

    @PostMapping("/skip")
    public String skip(
            Authentication authentication,
            @RequestParam Long tokenId,
            RedirectAttributes redirectAttributes) {

        Doctor doctor = getApprovedDoctor(authentication);

        if (doctor.getDepartment() == null) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "No department is assigned to your account.");

            return "redirect:/doctor/dashboard";
        }

        Long departmentId = doctor.getDepartment().getId();

        try {

            QueueToken token = queueTokenRepository.findById(tokenId)
                    .orElseThrow(() ->
                            new RuntimeException("Token not found."));

            if (token.getDepartment() == null
                    || !token.getDepartment().getId().equals(departmentId)) {

                throw new RuntimeException(
                        "You cannot access another department's patient.");
            }

            queueTokenService.skipPatient(tokenId);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Patient skipped successfully!");

        } catch (RuntimeException e) {

            redirectAttributes.addFlashAttribute(
                    "error", e.getMessage());
        }

        return "redirect:/doctor/dashboard";
    }
}
