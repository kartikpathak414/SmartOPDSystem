
package com.smartopd.system.service;

import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.VerificationDocument;
import com.smartopd.system.model.VerificationResult;

import com.smartopd.system.repository.VerificationDocumentRepository;
import com.smartopd.system.repository.VerificationResultRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class VerificationService {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    private static final Set<String> ALLOWED_DOCUMENT_TYPES = Set.of(
            "MEDICAL_LICENSE",
            "MEDICAL_REGISTRATION",
            "DEGREE_CERTIFICATE",
            "OTHER"
    );

    private final VerificationDocumentRepository documentRepository;
    private final VerificationResultRepository resultRepository;
    private final Path uploadDirectory;

    public VerificationService(
            VerificationDocumentRepository documentRepository,
            VerificationResultRepository resultRepository,
            @Value("${smartopd.file-upload-dir}") String uploadDirectory) {

        this.documentRepository = documentRepository;
        this.resultRepository = resultRepository;

        this.uploadDirectory = Paths.get(uploadDirectory)
                .toAbsolutePath()
                .normalize();
    }

    public List<VerificationDocument> getHospitalDocuments(Long hospitalId) {
        return documentRepository.findByHospitalId(hospitalId);
    }

    public List<VerificationDocument> getDoctorDocuments(Long doctorId) {
        return documentRepository.findByDoctorId(doctorId);
    }

    public List<VerificationResult> getHospitalResults(Long hospitalId) {
        return resultRepository.findByHospitalId(hospitalId);
    }

    public List<VerificationResult> getDoctorResults(Long doctorId) {
        return resultRepository.findByDoctorId(doctorId);
    }

    public List<VerificationResult> getPendingReviews() {
        return resultRepository.findByVerificationStatus("NEEDS_REVIEW");
    }

    @Transactional
    public VerificationResult saveVerificationResult(
            VerificationResult result) {

        if (result.getRiskScore() != null
                && (result.getRiskScore() < 0
                || result.getRiskScore() > 100)) {

            throw new IllegalArgumentException(
                    "Risk score must be between 0 and 100."
            );
        }

        return resultRepository.save(result);
    }

    @Transactional
    public VerificationDocument saveDocument(
            VerificationDocument document) {

        return documentRepository.save(document);
    }

    @Transactional
    public VerificationDocument uploadDoctorDocument(
            Doctor doctor,
            String documentType,
            MultipartFile file) {

        if (doctor == null || doctor.getId() == null) {
            throw new IllegalArgumentException("Invalid doctor account.");
        }

        if (documentType == null
                || !ALLOWED_DOCUMENT_TYPES.contains(documentType)) {
            throw new IllegalArgumentException("Invalid document type.");
        }

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a file.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "File size must not exceed 5 MB."
            );
        }

        String originalName = StringUtils.cleanPath(
                file.getOriginalFilename() == null
                        ? ""
                        : file.getOriginalFilename()
        );

        if (originalName.isBlank()
                || originalName.contains("..")
                || originalName.contains("/")
                || originalName.contains("\\")) {
            throw new IllegalArgumentException("Invalid filename.");
        }

        String extension = "";
        int dotIndex = originalName.lastIndexOf('.');

        if (dotIndex >= 0) {
            extension = originalName.substring(dotIndex).toLowerCase();
        }

        if (!Set.of(".pdf", ".jpg", ".jpeg", ".png").contains(extension)) {
            throw new IllegalArgumentException(
                    "Only PDF, JPG and PNG files are allowed."
            );
        }

        String contentType = validateFileSignature(file, extension);

        String storedFileName = UUID.randomUUID() + extension;

        Path target = uploadDirectory.resolve(storedFileName).normalize();

        if (!target.startsWith(uploadDirectory)) {
            throw new IllegalArgumentException("Invalid storage location.");
        }

        try {
            Files.createDirectories(uploadDirectory);

            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target);
            }

            VerificationDocument document = new VerificationDocument();

            document.setApplicantType("DOCTOR");
            document.setDoctor(doctor);
            document.setHospital(doctor.getHospital());
            document.setDocumentType(documentType);
            document.setOriginalFileName(originalName);
            document.setStoredFileName(storedFileName);
            document.setStoragePath(target.toString());
            document.setContentType(contentType);
            document.setFileSize(file.getSize());
            document.setVerificationStatus("PENDING");

            return documentRepository.save(document);

        } catch (IOException | RuntimeException e) {

            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // Preserve the original error.
            }

            throw new IllegalStateException(
                    "Unable to save the document. Please try again.", e
            );
        }
    }

    private String validateFileSignature(
            MultipartFile file,
            String extension) {

        try (InputStream input = file.getInputStream()) {

            byte[] header = input.readNBytes(8);

            boolean isPdf = header.length >= 5
                    && header[0] == '%'
                    && header[1] == 'P'
                    && header[2] == 'D'
                    && header[3] == 'F'
                    && header[4] == '-';

            boolean isJpeg = header.length >= 3
                    && (header[0] & 0xFF) == 0xFF
                    && (header[1] & 0xFF) == 0xD8
                    && (header[2] & 0xFF) == 0xFF;

            boolean isPng = header.length >= 8
                    && (header[0] & 0xFF) == 0x89
                    && header[1] == 'P'
                    && header[2] == 'N'
                    && header[3] == 'G'
                    && (header[4] & 0xFF) == 0x0D
                    && (header[5] & 0xFF) == 0x0A
                    && (header[6] & 0xFF) == 0x1A
                    && (header[7] & 0xFF) == 0x0A;

            if (extension.equals(".pdf") && isPdf) {
                return "application/pdf";
            }

            if ((extension.equals(".jpg") || extension.equals(".jpeg"))
                    && isJpeg) {
                return "image/jpeg";
            }

            if (extension.equals(".png") && isPng) {
                return "image/png";
            }

            throw new IllegalArgumentException(
                    "The file content does not match its extension."
            );

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to read uploaded file.", e
            );
        }
    }
}
