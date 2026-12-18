
package com.smartopd.system.service;

import org.springframework.stereotype.Service;

@Service
public class HospitalDocumentAIService {

    private final GeminiService geminiService;

    public HospitalDocumentAIService(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    public String analyzeHospitalDocument(
            String documentType,
            String extractedText) {

        if (documentType == null || documentType.isBlank()) {
            throw new IllegalArgumentException(
                    "Document type is required."
            );
        }

        if (extractedText == null || extractedText.isBlank()) {
            throw new IllegalArgumentException(
                    "Document text cannot be empty."
            );
        }

        String prompt = """
                You are an assistant for hospital registration
                document screening in India.

                Analyze the following document text.

                Document type: %s

                Document text:
                %s

                Return your findings in these sections:

                1. Document type consistency
                2. Hospital name found
                3. Registration number found
                4. Registration authority found
                5. Missing information
                6. Inconsistencies or suspicious details
                7. Recommended next step:
                   NEEDS_OFFICIAL_VERIFICATION,
                   NEEDS_REVIEW, or INCOMPLETE.

                Important:
                - Do not claim that the document is genuine.
                - Do not invent missing information.
                - Do not treat your analysis as official verification.
                - Flag uncertainty for human review.
                """.formatted(documentType, extractedText);

        return geminiService.generateResponse(prompt);
    }
}
