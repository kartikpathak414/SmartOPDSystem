
package com.smartopd.system.controller;

import com.smartopd.system.service.GeminiService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

@Controller
public class AiHealthAssistantController {

    private static final Logger logger =
            LoggerFactory.getLogger(AiHealthAssistantController.class);

    private final GeminiService geminiService;

    public AiHealthAssistantController(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    // Open AI Health Assistant page
    @GetMapping("/ai-health-assistant")
    public String showAiHealthAssistant() {
        return "ai-health-assistant";
    }

    // Receive patient message and generate AI response
    @PostMapping(
            value = "/ai-health-assistant/chat",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseBody
    public ResponseEntity<Map<String, String>> chatWithAssistant(
            @RequestParam("message") String message) {

        if (message == null || message.trim().isEmpty()) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "reply",
                            "Please enter a message before sending."
                    ));
        }

        if (message.length() > 4000) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "reply",
                            "Your message is too long. Please keep it under 4000 characters."
                    ));
        }

        try {
            String aiResponse =
                    geminiService.chatWithHealthAssistant(message);

            return ResponseEntity.ok(
                    Map.of("reply", aiResponse)
            );

        } catch (IllegalArgumentException ex) {

            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "reply",
                            ex.getMessage()
                    ));

        } catch (Exception ex) {

            logger.error(
                    "AI Health Assistant failed to generate a response.",
                    ex
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "reply",
                            "I'm having trouble connecting right now. Please try again in a moment."
                    ));
        }
    }
}
