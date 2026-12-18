
package com.smartopd.system.service;

import com.smartopd.system.model.Appointment;
import com.smartopd.system.model.Hospital;

import com.smartopd.system.repository.AppointmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class HospitalAnalyticsService {

    private final AppointmentRepository appointmentRepository;

    public HospitalAnalyticsService(
            AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    // Daily appointment records
    @Transactional(readOnly = true)
    public List<Appointment> getDailyAppointments(Hospital hospital) {

        validateHospital(hospital);

        return appointmentRepository
                .findAppointmentsByHospitalAndDateRange(
                        hospital.getId(),
                        LocalDate.now(),
                        LocalDate.now());
    }

    // Weekly appointment records (Monday to Sunday)
    @Transactional(readOnly = true)
    public List<Appointment> getWeeklyAppointments(Hospital hospital) {

        validateHospital(hospital);

        LocalDate today = LocalDate.now();

        LocalDate startDate = today.minusDays(
                today.getDayOfWeek().getValue() - 1);

        LocalDate endDate = startDate.plusDays(6);

        return appointmentRepository
                .findAppointmentsByHospitalAndDateRange(
                        hospital.getId(),
                        startDate,
                        endDate);
    }

    // Monthly appointment records
    @Transactional(readOnly = true)
    public List<Appointment> getMonthlyAppointments(Hospital hospital) {

        validateHospital(hospital);

        LocalDate today = LocalDate.now();

        LocalDate startDate = today.withDayOfMonth(1);
        LocalDate endDate = today.withDayOfMonth(
                today.lengthOfMonth());

        return appointmentRepository
                .findAppointmentsByHospitalAndDateRange(
                        hospital.getId(),
                        startDate,
                        endDate);
    }

    // Total appointments in hospital
    @Transactional(readOnly = true)
    public long getTotalAppointments(Hospital hospital) {

        validateHospital(hospital);

        return appointmentRepository.countAppointmentsByHospital(
                hospital.getId());
    }

    // Today's appointment count
    @Transactional(readOnly = true)
    public long getTodayAppointmentCount(Hospital hospital) {

        validateHospital(hospital);

        return appointmentRepository.countTodayAppointmentsByHospital(
                hospital.getId(),
                LocalDate.now());
    }

    // Unique patients
    @Transactional(readOnly = true)
    public long getTotalUniquePatients(Hospital hospital) {

        validateHospital(hospital);

        return appointmentRepository.countUniquePatientsByHospital(
                hospital.getId());
    }

    // Department-wise appointment statistics
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getDepartmentStatistics(
            Hospital hospital) {

        validateHospital(hospital);

        List<Object[]> results =
                appointmentRepository.getDepartmentAppointmentStatistics(
                        hospital.getId());

        List<Map<String, Object>> statistics = new ArrayList<>();

        for (Object[] result : results) {

            Map<String, Object> item = new LinkedHashMap<>();

            item.put("department", result[0]);
            item.put("appointments", result[1]);

            statistics.add(item);
        }

        return statistics;
    }

    // Appointment status statistics
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAppointmentStatusStatistics(
            Hospital hospital) {

        validateHospital(hospital);

        List<Object[]> results =
                appointmentRepository.getAppointmentStatusStatistics(
                        hospital.getId());

        List<Map<String, Object>> statistics = new ArrayList<>();

        for (Object[] result : results) {

            Map<String, Object> item = new LinkedHashMap<>();

            item.put("status", result[0]);
            item.put("count", result[1]);

            statistics.add(item);
        }

        return statistics;
    }

    // Appointment chart data for the last seven days
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getLastSevenDaysStatistics(
            Hospital hospital) {

        validateHospital(hospital);

        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(6);

        List<LocalDate> appointmentDates =
                appointmentRepository.findAppointmentDatesByHospitalBetween(
                        hospital.getId(),
                        startDate,
                        today);

        Map<LocalDate, Long> dailyCounts = new LinkedHashMap<>();

        for (int i = 0; i < 7; i++) {
            dailyCounts.put(startDate.plusDays(i), 0L);
        }

        for (LocalDate date : appointmentDates) {
            dailyCounts.merge(date, 1L, Long::sum);
        }

        List<Map<String, Object>> chartData = new ArrayList<>();

        for (Map.Entry<LocalDate, Long> entry
                : dailyCounts.entrySet()) {

            Map<String, Object> item = new LinkedHashMap<>();

            item.put("date", entry.getKey().toString());
            item.put("appointments", entry.getValue());

            chartData.add(item);
        }

        return chartData;
    }

    // Upcoming appointments
    @Transactional(readOnly = true)
    public List<Appointment> getUpcomingAppointments(
            Hospital hospital) {

        validateHospital(hospital);

        return appointmentRepository.findUpcomingAppointmentsByHospital(
                hospital.getId(),
                LocalDate.now());
    }

    private void validateHospital(Hospital hospital) {

        if (hospital == null || hospital.getId() == null) {
            throw new RuntimeException("Invalid hospital.");
        }
    }
}
