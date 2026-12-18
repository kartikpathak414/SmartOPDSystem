
package com.smartopd.system.controller;

import com.smartopd.system.model.Staff;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.model.Department;
import com.smartopd.system.repository.StaffRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;
import java.util.List;
import java.util.Objects;

@Controller
public class FinanceDashboardController {

    private final StaffRepository staffRepository;

    public FinanceDashboardController(StaffRepository staffRepository) {
        this.staffRepository = staffRepository;
    }

    @GetMapping("/finance/manager/dashboard")
    public String financeManagerDashboard(
            Principal principal,
            Model model) {

        Staff staff = getAuthenticatedFinanceStaff(
                principal, "FINANCE_MANAGER"
        );

        addStaffDetailsToModel(staff, model);

        return "finance/manager/dashboard";
    }

    @GetMapping("/finance/accountant/dashboard")
    public String accountantDashboard(
            Principal principal,
            Model model) {

        Staff staff = getAuthenticatedFinanceStaff(
                principal, "ACCOUNTANT"
        );

        addStaffDetailsToModel(staff, model);

        return "finance/accountant/dashboard";
    }

    @GetMapping("/finance/cashier/dashboard")
    public String cashierDashboard(
            Principal principal,
            Model model) {

        Staff staff = getAuthenticatedFinanceStaff(
                principal, "CASHIER"
        );

        addStaffDetailsToModel(staff, model);

        return "finance/cashier/dashboard";
    }

    @GetMapping("/finance/auditor/dashboard")
    public String auditorDashboard(
            Principal principal,
            Model model) {

        Staff staff = getAuthenticatedFinanceStaff(
                principal, "AUDITOR"
        );

        addStaffDetailsToModel(staff, model);

        return "finance/auditor/dashboard";
    }

    // Validate the logged-in finance employee and department.
    private Staff getAuthenticatedFinanceStaff(
            Principal principal,
            String requiredRole) {

        if (principal == null) {
            throw new AccessDeniedException("Login required.");
        }

        List<Staff> accounts =
                staffRepository.findByEmailIgnoreCaseAndLoginEnabledTrue(
                        principal.getName()
                );

        if (accounts.size() != 1) {
            throw new AccessDeniedException(
                    "Staff account could not be identified."
            );
        }

        Staff staff = accounts.get(0);

        Hospital hospital = staff.getHospital();
        Department department = staff.getDepartment();

        // Validate staff account and role.
        if (hospital == null
                || !Boolean.TRUE.equals(staff.getLoginEnabled())
                || !"ACTIVE".equalsIgnoreCase(
                staff.getEmploymentStatus())
                || !"APPROVED".equalsIgnoreCase(
                hospital.getStatus())
                || !requiredRole.equalsIgnoreCase(
                staff.getStaffRole())) {

            throw new AccessDeniedException(
                    "You are not authorized to access this dashboard."
            );
        }

        // Finance staff must have a department assignment.
        if (department == null) {
            throw new AccessDeniedException(
                    "You must be assigned to a department before accessing finance."
            );
        }

        // The assigned department must belong to the staff member's hospital.
        if (department.getHospital() == null
                || !Objects.equals(
                department.getHospital().getId(),
                hospital.getId())) {

            throw new AccessDeniedException(
                    "Your department does not belong to your hospital."
            );
        }

        return staff;
    }

    // Supply only the authenticated employee's department context.
    private void addStaffDetailsToModel(
            Staff staff,
            Model model) {

        model.addAttribute("staff", staff);
        model.addAttribute("hospital", staff.getHospital());
        model.addAttribute("department", staff.getDepartment());

        model.addAttribute("staffName", staff.getFullName());
        model.addAttribute("staffRole", staff.getStaffRole());

        model.addAttribute("hospitalId", staff.getHospital().getId());
        model.addAttribute("departmentId", staff.getDepartment().getId());
        model.addAttribute(
                "departmentName",
                staff.getDepartment().getName()
        );
    }
}
