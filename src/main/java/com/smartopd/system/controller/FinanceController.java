
package com.smartopd.system.controller;

import com.smartopd.system.model.InvoiceItem;
import com.smartopd.system.model.PatientInvoice;
import com.smartopd.system.model.Payment;
import com.smartopd.system.service.FinanceService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/finance")
public class FinanceController {

    private final FinanceService financeService;

    public FinanceController(FinanceService financeService) {
        this.financeService = financeService;
    }

    // Display invoices accessible to the logged-in finance employee.
    @GetMapping("/invoices")
    public String invoices(Model model) {

        List<PatientInvoice> invoices =
                financeService.getHospitalInvoices();

        model.addAttribute("invoices", invoices);

        return "finance/invoices/list";
    }

    // Display one invoice with its department-accessible items and payments.
    @GetMapping("/invoices/{invoiceId}")
    public String invoiceDetails(
            @PathVariable Long invoiceId,
            Model model) {

        PatientInvoice invoice =
                financeService.getInvoice(invoiceId);

        List<InvoiceItem> items =
                financeService.getInvoiceItems(invoiceId);

        List<Payment> payments =
                financeService.getInvoicePayments(invoiceId);

        model.addAttribute("invoice", invoice);
        model.addAttribute("items", items);
        model.addAttribute("payments", payments);

        return "finance/invoices/details";
    }

    // Create an invoice for an appointment.
    @PostMapping("/appointments/{appointmentId}/invoices")
    public String createInvoice(
            @PathVariable Long appointmentId,
            RedirectAttributes redirectAttributes) {

        PatientInvoice invoice =
                financeService.createInvoiceForAppointment(
                        appointmentId);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Patient invoice created successfully.");

        return "redirect:/finance/invoices/" + invoice.getId();
    }

    // Finalize an open invoice.
    @PostMapping("/invoices/{invoiceId}/finalize")
    public String finalizeInvoice(
            @PathVariable Long invoiceId,
            RedirectAttributes redirectAttributes) {

        financeService.finalizeInvoice(invoiceId);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Invoice finalized successfully.");

        return "redirect:/finance/invoices/" + invoiceId;
    }

    // Cancel an invoice if cancellation rules allow it.
    @PostMapping("/invoices/{invoiceId}/cancel")
    public String cancelInvoice(
            @PathVariable Long invoiceId,
            RedirectAttributes redirectAttributes) {

        financeService.cancelInvoice(invoiceId);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Invoice cancelled successfully.");

        return "redirect:/finance/invoices";
    }

    // Recalculate invoice totals.
    @PostMapping("/invoices/{invoiceId}/recalculate")
    public String recalculateInvoice(
            @PathVariable Long invoiceId,
            RedirectAttributes redirectAttributes) {

        financeService.recalculateInvoice(invoiceId);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Invoice totals recalculated successfully.");

        return "redirect:/finance/invoices/" + invoiceId;
    }

    // Record a cash payment.
    @PostMapping("/invoices/{invoiceId}/payments/cash")
    public String recordCashPayment(
            @PathVariable Long invoiceId,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) String remarks,
            RedirectAttributes redirectAttributes) {

        financeService.recordCashPayment(
                invoiceId,
                amount,
                remarks);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Cash payment recorded successfully.");

        return "redirect:/finance/invoices/" + invoiceId;
    }

    // Initiate an online payment.
    // The payment remains PENDING until verified by the payment gateway.
    @PostMapping("/invoices/{invoiceId}/payments/online")
    public String initiateOnlinePayment(
            @PathVariable Long invoiceId,
            @RequestParam BigDecimal amount,
            @RequestParam String paymentMethod,
            @RequestParam String transactionReference,
            RedirectAttributes redirectAttributes) {

        financeService.initiateOnlinePayment(
                invoiceId,
                amount,
                paymentMethod,
                transactionReference);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Online payment initiated. Awaiting gateway verification.");

        return "redirect:/finance/invoices/" + invoiceId;
    }
}
