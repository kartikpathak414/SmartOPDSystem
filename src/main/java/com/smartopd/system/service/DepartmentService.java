
package com.smartopd.system.service;

import com.smartopd.system.model.Department;
import com.smartopd.system.model.Hospital;
import com.smartopd.system.repository.DepartmentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public List<Department> getAllDepartments() {
        return departmentRepository.findAll();
    }

    public List<Department> getDepartmentsByHospital(Hospital hospital) {
        return departmentRepository.findByHospital(hospital);
    }

    @Transactional
    public Department addDepartment(
            String departmentName,
            String description,
            Hospital hospital) {

        if (hospital == null) {
            throw new RuntimeException("Hospital not found.");
        }

        if (departmentName == null || departmentName.isBlank()) {
            throw new RuntimeException("Department name is required.");
        }

        String cleanName = departmentName.trim();

        if (departmentRepository.existsByHospitalAndName(
                hospital, cleanName)) {
            throw new RuntimeException(
                    "This department already exists in your hospital.");
        }

        Department department = new Department();
        department.setName(cleanName);
        department.setDescription(
                description == null || description.isBlank()
                        ? cleanName + " department"
                        : description.trim()
        );
        department.setHospital(hospital);

        return departmentRepository.save(department);
    }

    public Department saveDepartment(Department department) {
        return departmentRepository.save(department);
    }
}
