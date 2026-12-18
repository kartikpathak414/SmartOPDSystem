
package com.smartopd.system.service;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Patient;
import com.smartopd.system.model.MedicalRecord;
import com.smartopd.system.model.MedicalReport;

import com.smartopd.system.repository.MedicalReportRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class MedicalReportService {

    private final MedicalReportReaderService reportReaderService;
    private final GeminiService geminiService;
    private final MedicalReportRepository medicalReportRepository;

    private final Path uploadDirectory;

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    public MedicalReportService(
            MedicalReportReaderService reportReaderService,
            GeminiService geminiService,
            MedicalReportRepository medicalReportRepository,
            @Value("${smartopd.file-upload-dir}") String uploadDirectory) {

        this.reportReaderService = reportReaderService;
        this.geminiService = geminiService;
        this.medicalReportRepository = medicalReportRepository;

        this.uploadDirectory = Paths.get(uploadDirectory)
                .toAbsolutePath()
                .normalize();
    }

    // ==========================================
    // AI REPORT SUMMARIZATION
    // ==========================================

    public String summarizeReport(MultipartFile file) {

        String reportText = reportReaderService.extractText(file);

        if (reportText == null || reportText.isBlank()) {
            throw new IllegalArgumentException(
                    "No readable text was found in the report."
            );
        }

        if (reportText.length() > 30000) {
            reportText = reportText.substring(0, 30000);
        }

        return geminiService.summarizeMedicalReport(reportText);
    }

    // ==========================================
    // UPLOAD AND SAVE MEDICAL REPORT
    // ==========================================

    @Transactional
    public MedicalReport uploadReport(
            Patient patient,
            Doctor doctor,
            MedicalRecord medicalRecord,
            String reportName,
            String reportType,
            String description,
            LocalDate reportDate,
            MultipartFile file) {

        if (patient == null || patient.getId() == null) {
            throw new IllegalArgumentException("Patient is required.");
        }

        if (doctor == null
                || !"DOCTOR".equals(doctor.getRole())
                || !"APPROVED".equals(doctor.getStatus())) {
            throw new SecurityException(
                    "Only approved doctors can upload medical reports."
            );
        }

        if (doctor.getHospital() == null
                || doctor.getHospital().getId() == null
                || !"APPROVED".equals(doctor.getHospital().getStatus())) {
            throw new SecurityException(
                    "Doctor must belong to an approved hospital."
            );
        }

        if (reportName == null || reportName.isBlank()) {
            throw new IllegalArgumentException("Report name is required.");
        }

        if (reportType == null || reportType.isBlank()) {
            throw new IllegalArgumentException("Report type is required.");
        }

        if (reportDate == null || reportDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Please enter a valid report date."
            );
        }

        if (medicalRecord != null) {

            if (medicalRecord.getPatient() == null
                    || !medicalRecord.getPatient().getId()
                    .equals(patient.getId())) {
                throw new SecurityException(
                        "Medical record does not belong to this patient."
                );
            }

            if (medicalRecord.getDoctor() == null
                    || medicalRecord.getDoctor().getHospital() == null
                    || medicalRecord.getDoctor().getHospital().getId() == null
                    || !medicalRecord.getDoctor().getHospital().getId()
                    .equals(doctor.getHospital().getId())) {
                throw new SecurityException(
                        "Medical record belongs to another hospital."
                );
            }
        }

        validateFile(file);

        String originalFileName = file.getOriginalFilename();
        String extension = getExtension(originalFileName);

        String storedFileName = UUID.randomUUID() + extension;

        Path reportDirectory = uploadDirectory
                .resolve("medical-reports")
                .normalize();

        if (!reportDirectory.startsWith(uploadDirectory)) {
            throw new IllegalStateException("Invalid storage directory.");
        }

        Path destination = reportDirectory
                .resolve(storedFileName)
                .normalize();

        if (!destination.startsWith(reportDirectory)) {
            throw new IllegalStateException("Invalid file path.");
        }

        try {

            Files.createDirectories(reportDirectory);

            Files.write(destination, file.getBytes());

            MedicalReport report = new MedicalReport();

            report.setPatient(patient);
            report.setDoctor(doctor);
            report.setMedicalRecord(medicalRecord);

            report.setReportName(reportName.trim());
            report.setReportType(reportType.trim());
            report.setDescription(
                    description == null ? null : description.trim()
            );

            report.setReportDate(reportDate);
            report.setOriginalFileName(originalFileName);
            report.setStoredFileName(storedFileName);
            report.setFilePath(destination.toString());
            report.setContentType(getValidatedContentType(file));
            report.setFileSize(file.getSize());
            report.setUploadedAt(LocalDateTime.now());

            try {
                return medicalReportRepository.save(report);
            } catch (RuntimeException e) {
                Files.deleteIfExists(destination);
                throw e;
            }

        } catch (IOException e) {

            try {
                Files.deleteIfExists(destination);
            } catch (IOException ignored) {
                // Preserve original error.
            }

            throw new IllegalStateException(
                    "Unable to store the medical report.", e
            );
        }
    }

    // ==========================================
    // SECURE REPORT RETRIEVAL
    // ==========================================

    @Transactional(readOnly = true)
    public MedicalReport getAuthorizedReport(
            Long reportId,
            Long hospitalId) {

        if (reportId == null || hospitalId == null) {
            throw new IllegalArgumentException(
                    "Report ID and hospital ID are required."
            );
        }

        MedicalReport report = medicalReportRepository
                .findByIdAndDoctorHospitalId(reportId, hospitalId)
                .orElseThrow(() ->
                        new SecurityException(
                                "Report not found or access denied."
                        ));

        if (report.getDoctor() == null
                || report.getDoctor().getHospital() == null
                || !hospitalId.equals(
                report.getDoctor().getHospital().getId())) {
            throw new SecurityException(
                    "You are not authorized to access this report."
            );
        }

        return report;
    }

    // ==========================================
    // SECURE REPORT FILE LOADING
    // ==========================================

    @Transactional(readOnly = true)
    public Resource loadReportFile(
            Long reportId,
            Long hospitalId) {

        MedicalReport report = getAuthorizedReport(
                reportId,
                hospitalId
        );

        String storedFileName = report.getStoredFileName();

        if (storedFileName == null || storedFileName.isBlank()) {
            throw new IllegalStateException(
                    "Report file is not available."
            );
        }

        // Only accept a generated filename, never a supplied path.
        if (!storedFileName.matches(
                "[a-fA-F0-9-]{36}\\.(pdf|jpg|jpeg|png)")) {
            throw new SecurityException(
                    "Invalid stored report filename."
            );
        }

        Path reportDirectory = uploadDirectory
                .resolve("medical-reports")
                .normalize();

        Path filePath = reportDirectory
                .resolve(storedFileName)
                .normalize();

        if (!filePath.startsWith(reportDirectory)) {
            throw new SecurityException("Invalid report file path.");
        }

        try {

            if (!Files.isRegularFile(filePath)
                    || !Files.isReadable(filePath)) {
                throw new IllegalStateException(
                        "Report file is missing or cannot be read."
                );
            }

            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                throw new IllegalStateException(
                        "Unable to access the report file."
                );
            }

            return resource;

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to load the medical report.", e
            );
        }
    }

    // ==========================================
    // FILE VALIDATION
    // ==========================================

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please select a medical report file."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Maximum report file size is 5 MB."
            );
        }

        String extension = getExtension(file.getOriginalFilename());

        if (!extension.equals(".pdf")
                && !extension.equals(".jpg")
                && !extension.equals(".jpeg")
                && !extension.equals(".png")) {

            throw new IllegalArgumentException(
                    "Only PDF, JPG, JPEG and PNG files are allowed."
            );
        }

        try {

            byte[] bytes = file.getBytes();

            boolean validPdf = extension.equals(".pdf")
                    && bytes.length >= 5
                    && bytes[0] == '%'
                    && bytes[1] == 'P'
                    && bytes[2] == 'D'
                    && bytes[3] == 'F'
                    && bytes[4] == '-';

            boolean validJpeg = (
                    extension.equals(".jpg")
                            || extension.equals(".jpeg"))
                    && bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;

            boolean validPng = extension.equals(".png")
                    && bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 'P'
                    && bytes[2] == 'N'
                    && bytes[3] == 'G'
                    && (bytes[4] & 0xFF) == 0x0D
                    && (bytes[5] & 0xFF) == 0x0A
                    && (bytes[6] & 0xFF) == 0x1A
                    && (bytes[7] & 0xFF) == 0x0A;

            if (!validPdf && !validJpeg && !validPng) {
                throw new IllegalArgumentException(
                        "The selected file does not match its file extension."
                );
            }

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to validate the uploaded file.", e
            );
        }
    }

    // ==========================================
    // FILE EXTENSION
    // ==========================================

    private String getExtension(String fileName) {

        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("Invalid file name.");
        }

        String cleanName = Paths.get(fileName)
                .getFileName()
                .toString();

        int dotIndex = cleanName.lastIndexOf('.');

        if (dotIndex < 0) {
            throw new IllegalArgumentException(
                    "File extension is missing."
            );
        }

        return cleanName.substring(dotIndex)
                .toLowerCase(Locale.ROOT);
    }

    // ==========================================
    // VALIDATED CONTENT TYPE
    // ==========================================

    private String getValidatedContentType(MultipartFile file) {

        String extension = getExtension(file.getOriginalFilename());

        return switch (extension) {
            case ".pdf" -> "application/pdf";
            case ".jpg", ".jpeg" -> "image/jpeg";
            case ".png" -> "image/png";
            default -> throw new IllegalArgumentException(
                    "Unsupported report file type."
            );
        };
    }
}
