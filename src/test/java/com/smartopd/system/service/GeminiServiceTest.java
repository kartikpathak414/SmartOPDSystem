
package com.smartopd.system.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
class GeminiServiceTest {

    @Autowired
    private GeminiService geminiService;

    @Test
    void testGeminiConnection() {

        String response = geminiService.generateResponse(
                "Reply with exactly: Gemini connection successful."
        );

        assertNotNull(response);
        assertFalse(response.isBlank());

        System.out.println("Gemini Response: " + response);
    }
}
