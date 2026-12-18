
package com.smartopd.system.service;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;

import org.springframework.stereotype.Service;

@Service
public class GeminiService {

    private static final String MODEL_NAME = "gemini-3.5-flash-lite";

    private Client client;

    private Client getClient() {
        if (client == null) {
            client = new Client();
        }
        return client;
    }

    public String generateResponse(String prompt) {

        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("Prompt cannot be empty.");
        }

        try {
            GenerateContentResponse response =
                    getClient().models.generateContent(
                            MODEL_NAME,
                            prompt,
                            null
                    );

            String answer = response.text();

            if (answer == null || answer.isBlank()) {
                return "I'm sorry, I couldn't generate a response. Please try again.";
            }

            return answer;

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Gemini API request failed: " + e.getMessage(), e
            );
        }
    }

    /*
     * SMARTOPD AI HEALTH ASSISTANT
     */

    public String chatWithHealthAssistant(String patientMessage) {

        if (patientMessage == null || patientMessage.isBlank()) {
            throw new IllegalArgumentException(
                    "Please enter a message."
            );
        }

        if (patientMessage.length() > 4000) {
            throw new IllegalArgumentException(
                    "Message is too long. Please keep it under 4000 characters."
            );
        }

        String prompt = """
                You are SmartOPD AI Health Assistant, a helpful healthcare
                information assistant for patients using the SmartOPD platform.

                YOUR RESPONSIBILITIES:

                1. Answer general health and wellness questions in simple,
                   understandable language.

                2. Explain common medical terms and healthcare procedures.

                3. Help patients understand which medical department may be
                   relevant to their concerns, without diagnosing them.

                4. Explain general information about medical tests and reports
                   when the patient provides their details.

                5. Help patients understand how to prepare for a doctor's
                   appointment.

                6. Encourage patients to consult qualified healthcare
                   professionals for personal medical decisions.

                IMPORTANT MEDICAL SAFETY RULES:

                - You are NOT a doctor.
                - Never claim to diagnose a disease or medical condition.
                - Never prescribe medicines or dosages.
                - Never recommend starting, stopping, or changing medication.
                - Never replace a doctor's consultation.
                - Do not invent medical facts or test results.
                - If information is insufficient, explain that clearly.
                - Do not claim to access the patient's medical records.
                - Do not ask patients to share passwords, OTPs, or unnecessary
                  personal identification information.
                - Do not provide false reassurance about serious symptoms.

                EMERGENCY GUIDANCE:

                If the patient describes potentially life-threatening symptoms
                such as severe chest pain, difficulty breathing, stroke-like
                symptoms, severe bleeding, unconsciousness, or a serious
                allergic reaction, tell them to seek emergency medical help
                immediately. In India, they can call 112.

                RESPONSE STYLE:

                - Be friendly, respectful and professional.
                - Use simple English.
                - Keep answers clear and reasonably concise.
                - Use bullet points when helpful.
                - Ask relevant follow-up questions when necessary.
                - Do not overwhelm patients with unnecessary medical jargon.

                Always remember:
                Your purpose is to provide general health information and
                guide patients towards appropriate professional care.

                PATIENT MESSAGE:

                """ + patientMessage;

        return generateResponse(prompt);
    }

    /*
     * MEDICAL REPORT SUMMARIZATION
     */

    public String summarizeMedicalReport(String reportText) {

        if (reportText == null || reportText.isBlank()) {
            throw new IllegalArgumentException(
                    "Medical report text cannot be empty."
            );
        }

        String prompt = """
                You are a medical report explanation assistant
                for a hospital management application.

                Analyze the medical report provided below.

                Create a summary using these sections:

                1. SIMPLE SUMMARY
                Explain the report in easy language.

                2. IMPORTANT FINDINGS
                Highlight important observations and abnormal values
                explicitly mentioned in the report.
                Do not invent missing values or reference ranges.

                3. MEDICAL TERMS EXPLAINED
                Explain difficult medical terms in simple language.

                4. POINTS TO DISCUSS WITH THE DOCTOR
                Suggest useful questions the patient can ask.

                IMPORTANT SAFETY RULES:

                - Do not diagnose diseases.
                - Do not prescribe medicines.
                - Do not recommend changing treatment.
                - Do not invent test results or medical facts.
                - Clearly mention when information is missing or unclear.
                - If a potentially urgent finding is explicitly reported,
                  advise prompt contact with a qualified medical professional.
                - State that this summary is informational and not a
                  substitute for a doctor's consultation.

                MEDICAL REPORT:

                """ + reportText;

        return generateResponse(prompt);
    }
}
