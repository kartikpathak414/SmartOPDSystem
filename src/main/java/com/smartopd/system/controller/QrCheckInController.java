
package com.smartopd.system.controller;

import com.smartopd.system.service.QrCheckInService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/staff/qr-check-in")
public class QrCheckInController {

    private final QrCheckInService qrCheckInService;

    public QrCheckInController(QrCheckInService qrCheckInService) {
        this.qrCheckInService = qrCheckInService;
    }

    @GetMapping
    public String showCheckInPage() {
        return "staff-qr-check-in";
    }

    @PostMapping
    public String checkIn(
            @RequestParam String qrToken,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            String message = qrCheckInService.checkIn(
                    qrToken,
                    authentication.getName()
            );

            redirectAttributes.addFlashAttribute("success", message);

        } catch (RuntimeException exception) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    exception.getMessage()
            );
        }

        return "redirect:/staff/qr-check-in";
    }
}
