
package com.smartopd.system.controller;

import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.AppointmentPayment;
import com.smartopd.system.model.Department;
import com.smartopd.system.model.Doctor;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.HospitalPaymentGateway;
import com.smartopd.system.model.Patient;

import com.smartopd.system.repository.AppointmentPaymentRepository;
import com.smartopd.system.repository.AppointmentRepository;
import com.smartopd.system.repository.HospitalPaymentGatewayRepository;
import com.smartopd.system.repository.HospitalRepository;
import com.smartopd.system.repository.PatientRepository;
import com.smartopd.system.repository.DoctorRepository;

import com.smartopd.system.service.AppointmentService;
import com.smartopd.system.service.payment.AppointmentPaymentService;
import com.smartopd.system.service.DepartmentService;
import com.smartopd.system.service.payment.PaymentGatewayProvider;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final AppointmentPaymentService appointmentPaymentService;
    private final DepartmentService departmentService;

    private final PatientRepository patientRepository;
    private final HospitalRepository hospitalRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final HospitalPaymentGatewayRepository gatewayRepository;
    private final AppointmentPaymentRepository appointmentPaymentRepository;

    public AppointmentController(
            AppointmentService appointmentService,
            AppointmentPaymentService appointmentPaymentService,
            DepartmentService departmentService,
            PatientRepository patientRepository,
            HospitalRepository hospitalRepository,
            DoctorRepository doctorRepository,
            AppointmentRepository appointmentRepository,
            HospitalPaymentGatewayRepository gatewayRepository,
            AppointmentPaymentRepository appointmentPaymentRepository) {

        this.appointmentService = appointmentService;
        this.appointmentPaymentService = appointmentPaymentService;
        this.departmentService = departmentService;
        this.patientRepository = patientRepository;
        this.hospitalRepository = hospitalRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.gatewayRepository = gatewayRepository;
        this.appointmentPaymentRepository = appointmentPaymentRepository;
    }

    // ==========================================
    // GET APPROVED HOSPITAL
    // ==========================================

    private Hospital getApprovedHospital(Long hospitalId) {

        if (hospitalId == null) {
            throw new IllegalArgumentException("Please select a hospital.");
        }

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Hospital not found."));

        if (!"APPROVED".equalsIgnoreCase(hospital.getStatus())) {
            throw new IllegalArgumentException(
                    "Appointments are available only at approved hospitals.");
        }

        return hospital;
    }

    // ==========================================
    // GET LOGGED-IN PATIENT
    // ==========================================

    private Patient getLoggedInPatient(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new IllegalStateException("Please log in as a patient.");
        }

        return patientRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("Patient account not found."));
    }

    // ==========================================
    // SHOW APPOINTMENT BOOKING PAGE
    // ==========================================

    @GetMapping("/book-appointment")
    public String showBookingPage(
            @RequestParam(required = false) Long hospitalId,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (hospitalId == null) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Please select a hospital before booking an appointment."
            );
            return "redirect:/search-hospitals";
        }

        try {
            Hospital hospital = getApprovedHospital(hospitalId);

            model.addAttribute("hospital", hospital);
            model.addAttribute(
                    "departments",
                    departmentService.getDepartmentsByHospital(hospital)
            );
            model.addAttribute("minDate", LocalDate.now());

            return "book-appointment";

        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("error", exception.getMessage());
            return "redirect:/search-hospitals";
        }
    }

    // ==========================================
    // GET DOCTORS FOR SELECTED DEPARTMENT
    // ==========================================

    @GetMapping("/appointment/doctors")
    @ResponseBody
    public List<Map<String, Object>> getDoctorsForAppointment(
            @RequestParam Long hospitalId,
            @RequestParam Long departmentId) {

        Hospital hospital = getApprovedHospital(hospitalId);

        Department department = departmentService
                .getDepartmentsByHospital(hospital)
                .stream()
                .filter(d -> d.getId().equals(departmentId))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Department does not belong to this hospital."));

        List<Doctor> doctors = doctorRepository
                .findByHospitalAndDepartmentIdAndStatusOrderByFullNameAsc(
                        hospital,
                        department.getId(),
                        "APPROVED"
                );

        return doctors.stream()
                .map(doctor -> {
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("id", doctor.getId());
                    data.put("fullName", doctor.getFullName());
                    return data;
                })
                .toList();
    }

    // ==========================================
    // RESERVE APPOINTMENT SLOT
    // ==========================================

    @PostMapping("/book-appointment")
    public String bookAppointment(
            Authentication authentication,
            @RequestParam Long hospitalId,
            @RequestParam Long departmentId,
            @RequestParam Long doctorId,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate appointmentDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime appointmentTime,

            RedirectAttributes redirectAttributes) {

        try {
            Patient patient = getLoggedInPatient(authentication);
            Hospital hospital = getApprovedHospital(hospitalId);

            Department department = departmentService
                    .getDepartmentsByHospital(hospital)
                    .stream()
                    .filter(d -> d.getId().equals(departmentId))
                    .findFirst()
                    .orElseThrow(() ->
                            new IllegalArgumentException("Invalid department selected."));

            Doctor doctor = doctorRepository.findById(doctorId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Doctor not found."));

            if (doctor.getHospital() == null
                    || doctor.getDepartment() == null
                    || !doctor.getHospital().getId().equals(hospital.getId())
                    || !doctor.getDepartment().getId().equals(department.getId())
                    || !"APPROVED".equalsIgnoreCase(doctor.getStatus())) {

                throw new IllegalArgumentException(
                        "Please select an approved doctor from the selected department and hospital.");
            }

            if (appointmentDate == null
                    || appointmentDate.isBefore(LocalDate.now())) {
                throw new IllegalArgumentException(
                        "Please select today or a future appointment date.");
            }

            if (appointmentTime == null) {
                throw new IllegalArgumentException("Please select an appointment time.");
            }

            Appointment appointment = appointmentService.reserveAppointmentSlot(
                    patient,
                    departmentId,
                    doctorId,
                    appointmentDate,
                    appointmentTime
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Your slot has been temporarily reserved. Complete payment within 10 minutes."
            );

            return "redirect:/payment/appointment/" + appointment.getId();

        } catch (RuntimeException exception) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    exception.getMessage() != null
                            ? exception.getMessage()
                            : "Unable to reserve appointment."
            );

            return "redirect:/book-appointment?hospitalId=" + hospitalId;
        }
    }

    // ==========================================
    // SHOW APPOINTMENT PAYMENT PAGE
    // ==========================================

    @GetMapping("/payment/appointment/{appointmentId}")
    public String showAppointmentPaymentPage(
            @PathVariable Long appointmentId,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            Patient patient = getLoggedInPatient(authentication);

            Appointment appointment = appointmentRepository.findById(appointmentId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Appointment not found."));

            if (appointment.getPatient() == null
                    || !appointment.getPatient().getId().equals(patient.getId())) {
                throw new IllegalArgumentException(
                        "You are not authorized to access this appointment.");
            }

            if (!"PENDING_PAYMENT".equalsIgnoreCase(appointment.getStatus())) {
                throw new IllegalArgumentException(
                        "This appointment is no longer awaiting payment.");
            }

            Hospital hospital = appointment.getDepartment().getHospital();

            if (!hospital.isOnlineBookingEnabled()
                    || hospital.getAppointmentBookingFee() == null
                    || hospital.getAppointmentBookingFee().signum() <= 0) {
                throw new IllegalArgumentException(
                        "Online appointment booking is not currently available at this hospital.");
            }

            List<HospitalPaymentGateway> gateways =
                    gatewayRepository.findByHospitalIdAndEnabledTrueAndVerificationStatus(
                            hospital.getId(),
                            "VERIFIED"
                    );

            if (gateways.isEmpty()) {
                throw new IllegalArgumentException(
                        "No verified online payment gateway is available for this hospital.");
            }

            model.addAttribute("appointment", appointment);
            model.addAttribute("hospital", hospital);
            model.addAttribute("bookingFee", hospital.getAppointmentBookingFee());
            model.addAttribute("gateways", gateways);

            return "appointment-payment";

        } catch (RuntimeException exception) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    exception.getMessage() != null
                            ? exception.getMessage()
                            : "Unable to open payment page."
            );

            return "redirect:/my-appointments";
        }
    }

    // ==========================================
    // CREATE PAYMENT ORDER
    // ==========================================

    @PostMapping("/payment/appointment/{appointmentId}/order")
    public String createAppointmentPaymentOrder(
            @PathVariable Long appointmentId,
            @RequestParam Long gatewayId,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            Patient patient = getLoggedInPatient(authentication);

            Appointment appointment = appointmentRepository.findById(appointmentId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Appointment not found."));

            if (appointment.getPatient() == null
                    || !appointment.getPatient().getId().equals(patient.getId())) {
                throw new IllegalArgumentException(
                        "You are not authorized to pay for this appointment.");
            }

            PaymentGatewayProvider.GatewayOrderResponse order =
                    appointmentPaymentService.createPaymentOrder(
                            appointmentId,
                            patient.getId(),
                            gatewayId
                    );

            List<AppointmentPayment> payments =
                    appointmentPaymentRepository
                            .findByAppointmentIdOrderByCreatedAtDesc(appointmentId);

            AppointmentPayment payment = payments.stream()
                    .filter(p -> order.gatewayOrderId().equals(p.getGatewayOrderId()))
                    .findFirst()
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "Payment record could not be located."));

            model.addAttribute("appointment", appointment);
            model.addAttribute("payment", payment);
            model.addAttribute("gatewayOrder", order);
            model.addAttribute("gatewayMetadata", order.metadata());

            return "appointment-checkout";

        } catch (RuntimeException exception) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    exception.getMessage() != null
                            ? exception.getMessage()
                            : "Unable to create payment order."
            );

            return "redirect:/payment/appointment/" + appointmentId;
        }
    }

    // ==========================================
    // VERIFY PAYMENT
    // ==========================================

    @PostMapping("/payment/appointment/verify")
    public String verifyAppointmentPayment(
            @RequestParam Long paymentId,
            @RequestParam String razorpay_order_id,
            @RequestParam String razorpay_payment_id,
            @RequestParam String razorpay_signature,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            Patient patient = getLoggedInPatient(authentication);

            Map<String, String> paymentData = new LinkedHashMap<>();
            paymentData.put("razorpay_order_id", razorpay_order_id);
            paymentData.put("razorpay_payment_id", razorpay_payment_id);
            paymentData.put("razorpay_signature", razorpay_signature);

            AppointmentPayment payment =
                    appointmentPaymentService.verifyPayment(
                            paymentId,
                            patient.getId(),
                            paymentData
                    );

            if (!"SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "Payment has not been confirmed. Please check the payment status before trying again."
                );

                return "redirect:/my-appointments";
            }

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Payment verified and appointment confirmed successfully."
            );

            return "redirect:/my-appointments";

        } catch (RuntimeException exception) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    exception.getMessage() != null
                            ? exception.getMessage()
                            : "Payment verification failed."
            );

            return "redirect:/my-appointments";
        }
    }

    // ==========================================
    // UPDATE PATIENT TRAVEL TIME
    // ==========================================

    @PostMapping("/patient/appointments/{id}/travel-time")
    public String updateTravelTime(
            @PathVariable Long id,
            @RequestParam Integer travelMinutes,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            Patient patient = getLoggedInPatient(authentication);

            Appointment appointment = appointmentService.updateTravelDuration(
                    id,
                    patient,
                    travelMinutes
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Travel duration saved successfully! Suggested departure time: "
                            + appointment.getSuggestedDepartureTime().toLocalTime()
            );

        } catch (RuntimeException exception) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    exception.getMessage() != null
                            ? exception.getMessage()
                            : "Unable to update travel details."
            );
        }

        return "redirect:/my-appointments";
    }
}
