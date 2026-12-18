
package com.smartopd.system.controller;

import com.smartopd.system.service.VerificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/verification")
public class VerificationController {

    private final VerificationService verificationService;

    public VerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @GetMapping("/pending")
    public String pendingReviews(Model model) {

        model.addAttribute(
                "pendingReviews",
                verificationService.getPendingReviews()
        );

        return "verification-pending";
    }
}
