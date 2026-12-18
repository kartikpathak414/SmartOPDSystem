
package com.smartopd.system.controller;

import com.smartopd.system.model.Patient;
import com.smartopd.system.model.QueueToken;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.service.QueueTokenService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Controller
public class QueueTokenController {

    private final QueueTokenService queueTokenService;
    private final PatientRepository patientRepository;

    public QueueTokenController(
            QueueTokenService queueTokenService,
            PatientRepository patientRepository) {

        this.queueTokenService = queueTokenService;
        this.patientRepository = patientRepository;
    }

    @GetMapping("/queue-status")
    public String queueStatus(
            Authentication authentication,
            Model model) {

        Patient patient = patientRepository
                .findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("Patient not found"));

        List<QueueToken> tokens =
                queueTokenService.getPatientTokens(patient);

        Map<Long, Long> patientsAhead = new HashMap<>();
        Map<Long, Long> estimatedWaitingMinutes = new HashMap<>();

        for (QueueToken token : tokens) {

            long ahead =
                    queueTokenService.getPatientsAhead(token);

            long waitingTime =
                    queueTokenService.getEstimatedWaitingMinutes(token);

            patientsAhead.put(token.getId(), ahead);

            estimatedWaitingMinutes.put(
                    token.getId(), waitingTime
            );
        }

        model.addAttribute("tokens", tokens);
        model.addAttribute("patientsAhead", patientsAhead);
        model.addAttribute(
                "estimatedWaitingMinutes",
                estimatedWaitingMinutes
        );

        return "queue-status";
    }
}
