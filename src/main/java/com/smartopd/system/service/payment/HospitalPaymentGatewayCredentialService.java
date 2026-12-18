
package com.smartopd.system.service.payment;

import com.smartopd.system.model.HospitalPaymentGateway;
import com.smartopd.system.model.HospitalPaymentGatewayCredential;

import com.smartopd.system.repository.HospitalPaymentGatewayCredentialRepository;
import com.smartopd.system.repository.HospitalPaymentGatewayRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HospitalPaymentGatewayCredentialService {

    private static final String ENCRYPTION_KEY_VERSION = "v1";

    private final HospitalPaymentGatewayRepository gatewayRepository;
    private final HospitalPaymentGatewayCredentialRepository credentialRepository;
    private final PaymentCredentialEncryptionService encryptionService;

    public HospitalPaymentGatewayCredentialService(
            HospitalPaymentGatewayRepository gatewayRepository,
            HospitalPaymentGatewayCredentialRepository credentialRepository,
            PaymentCredentialEncryptionService encryptionService) {

        this.gatewayRepository = gatewayRepository;
        this.credentialRepository = credentialRepository;
        this.encryptionService = encryptionService;
    }

    // ==========================================
    // SAVE ENCRYPTED GATEWAY CREDENTIALS
    // ==========================================

    @Transactional
    public void saveCredentials(
            Long gatewayId,
            Long hospitalId,
            String apiKey,
            String apiSecret,
            String webhookSecret) {

        validateRequired(apiKey, "API key");
        validateRequired(apiSecret, "API secret");

        HospitalPaymentGateway gateway = gatewayRepository
                .findByIdAndHospitalIdForUpdate(gatewayId, hospitalId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment gateway not found for this hospital."
                ));

        HospitalPaymentGatewayCredential credential =
                credentialRepository.findByGatewayIdForUpdate(gatewayId)
                        .orElseGet(() -> {
                            HospitalPaymentGatewayCredential newCredential =
                                    new HospitalPaymentGatewayCredential();

                            newCredential.setGateway(gateway);
                            return newCredential;
                        });

        credential.setEncryptedApiKey(
                encryptionService.encrypt(apiKey)
        );

        credential.setEncryptedApiSecret(
                encryptionService.encrypt(apiSecret)
        );

        if (webhookSecret != null && !webhookSecret.isBlank()) {
            credential.setEncryptedWebhookSecret(
                    encryptionService.encrypt(webhookSecret)
            );
        }

        credential.setEncryptionKeyVersion(ENCRYPTION_KEY_VERSION);

        credentialRepository.save(credential);
    }

    // ==========================================
    // GET AND DECRYPT GATEWAY CREDENTIALS
    // ==========================================

    @Transactional(readOnly = true)
    public DecryptedGatewayCredentials getCredentials(
            Long gatewayId,
            Long hospitalId) {

        // Non-locking lookup because this is a read-only operation.
        gatewayRepository.findByIdAndHospitalId(gatewayId, hospitalId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment gateway not found for this hospital."
                ));

        HospitalPaymentGatewayCredential credential =
                credentialRepository.findByGatewayId(gatewayId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Payment gateway credentials are not configured."
                        ));

        if (!ENCRYPTION_KEY_VERSION.equals(
                credential.getEncryptionKeyVersion())) {

            throw new IllegalStateException(
                    "Unsupported payment credential encryption key version."
            );
        }

        String apiKey = encryptionService.decrypt(
                credential.getEncryptedApiKey()
        );

        String apiSecret = encryptionService.decrypt(
                credential.getEncryptedApiSecret()
        );

        String webhookSecret = null;

        if (credential.getEncryptedWebhookSecret() != null) {
            webhookSecret = encryptionService.decrypt(
                    credential.getEncryptedWebhookSecret()
            );
        }

        return new DecryptedGatewayCredentials(
                apiKey,
                apiSecret,
                webhookSecret
        );
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    private void validateRequired(String value, String fieldName) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " is required."
            );
        }
    }

    // ==========================================
    // DECRYPTED CREDENTIALS DTO
    // ==========================================

    public record DecryptedGatewayCredentials(
            String apiKey,
            String apiSecret,
            String webhookSecret
    ) {
    }
}
