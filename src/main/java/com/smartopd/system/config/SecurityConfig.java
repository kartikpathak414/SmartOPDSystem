
package com.smartopd.system.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        SavedRequestAwareAuthenticationSuccessHandler patientSuccessHandler =
                new SavedRequestAwareAuthenticationSuccessHandler();

        patientSuccessHandler.setDefaultTargetUrl("/dashboard");
        patientSuccessHandler.setAlwaysUseDefaultTargetUrl(false);

        http
                // Exempt only Razorpay webhooks from CSRF.
                // Webhook authenticity will be checked using Razorpay signatures.
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/webhooks/razorpay/**")
                )

                .authorizeHttpRequests(auth -> auth

                        // Public pages and resources
                        .requestMatchers(
                                "/",
                                "/register",
                                "/login",
                                "/error",
                                "/style.css",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/assets/**",
                                "/webjars/**",
                                "/favicon.ico",
                                "/search-hospitals",
                                "/doctor/register",
                                "/doctor/register/departments/**",
                                "/doctor/register-hospital",

                                // AI Health Assistant
                                "/ai-health-assistant",
                                "/ai-health-assistant/chat",

                                // Razorpay webhook endpoint
                                "/webhooks/razorpay/**"
                        ).permitAll()

                        // Super Admin only
                        .requestMatchers("/platform-admin/admins/**")
                        .hasRole("SUPER_ADMIN")

                        // Platform Admin and Super Admin
                        .requestMatchers(
                                "/platform-admin/**",
                                "/verification/**"
                        ).hasAnyRole(
                                "PLATFORM_ADMIN",
                                "SUPER_ADMIN"
                        )

                        // Hospital Admin only
                        .requestMatchers("/hospital-admin/**")
                        .hasRole("HOSPITAL_ADMIN")

                        // Finance Manager only
                        .requestMatchers("/finance/manager/**")
                        .hasRole("FINANCE_MANAGER")

                        // Accountant and Finance Manager
                        .requestMatchers("/finance/accountant/**")
                        .hasAnyRole("FINANCE_MANAGER", "ACCOUNTANT")

                        // Cashier and Finance Manager
                        .requestMatchers("/finance/cashier/**")
                        .hasAnyRole("FINANCE_MANAGER", "CASHIER")

                        // Auditor and Finance Manager
                        .requestMatchers("/finance/auditor/**")
                        .hasAnyRole("FINANCE_MANAGER", "AUDITOR")

                        // Shared finance pages
                        .requestMatchers("/finance/**")
                        .hasAnyRole(
                                "FINANCE_MANAGER",
                                "ACCOUNTANT",
                                "CASHIER",
                                "AUDITOR"
                        )

                        // Patient medical records
                        .requestMatchers(
                                "/patient/medical-records/**",
                                "/patient/prescriptions/**",
                                "/patient/appointments/*/qr"
                        ).hasRole("PATIENT")

                        // Doctor medical records
                        .requestMatchers(
                                "/doctor/medical-records/**",
                                "/doctor/prescriptions/**"
                        ).hasRole("DOCTOR")

                        // Staff QR check-in
                        .requestMatchers("/staff/qr-check-in/**")
                        .hasAnyRole("DOCTOR", "HOSPITAL_ADMIN")

                        // Patient dashboard pages
                        .requestMatchers(
                                "/dashboard",
                                "/book-appointment",
                                "/my-appointments",
                                "/profile",
                                "/queue-status"
                        ).hasRole("PATIENT")

                        // Doctor pages
                        .requestMatchers("/doctor/**")
                        .hasAnyRole("DOCTOR", "HOSPITAL_ADMIN")

                        // Everything else requires authentication
                        .anyRequest().authenticated()
                )

                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")

                        .successHandler((request, response, authentication) -> {

                            boolean isSuperAdmin =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_SUPER_ADMIN"));

                            boolean isPlatformAdmin =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_PLATFORM_ADMIN"));

                            boolean isHospitalAdmin =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_HOSPITAL_ADMIN"));

                            boolean isDoctor =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_DOCTOR"));

                            boolean isPatient =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_PATIENT"));

                            boolean isFinanceManager =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_FINANCE_MANAGER"));

                            boolean isAccountant =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_ACCOUNTANT"));

                            boolean isCashier =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_CASHIER"));

                            boolean isAuditor =
                                    authentication.getAuthorities().stream()
                                            .anyMatch(a -> a.getAuthority()
                                                    .equals("ROLE_AUDITOR"));

                            if (isSuperAdmin) {
                                response.sendRedirect("/platform-admin/dashboard");

                            } else if (isPlatformAdmin) {
                                response.sendRedirect("/platform-admin/dashboard");

                            } else if (isHospitalAdmin) {
                                response.sendRedirect("/hospital-admin/dashboard");

                            } else if (isDoctor) {
                                response.sendRedirect("/doctor/dashboard");

                            } else if (isPatient) {
                                patientSuccessHandler.onAuthenticationSuccess(
                                        request,
                                        response,
                                        authentication
                                );

                            } else if (isFinanceManager) {
                                response.sendRedirect("/finance/manager/dashboard");

                            } else if (isAccountant) {
                                response.sendRedirect("/finance/accountant/dashboard");

                            } else if (isCashier) {
                                response.sendRedirect("/finance/cashier/dashboard");

                            } else if (isAuditor) {
                                response.sendRedirect("/finance/auditor/dashboard");

                            } else {
                                response.sendError(
                                        403,
                                        "Your account does not have a valid application role."
                                );
                            }
                        })

                        .failureUrl("/login?error")
                        .permitAll()
                )

                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .permitAll()
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
