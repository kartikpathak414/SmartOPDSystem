
package com.smartopd.system.controller;

import com.smartopd.system.model.Hospital;
import com.smartopd.system.repository.HospitalRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class HospitalController {

    private final HospitalRepository hospitalRepository;

    public HospitalController(HospitalRepository hospitalRepository) {
        this.hospitalRepository = hospitalRepository;
    }

    @GetMapping("/search-hospitals")
    public String searchHospitals(
            @RequestParam(required = false, defaultValue = "") String keyword,
            Model model) {

        String searchKeyword = keyword.trim();

        List<Hospital> hospitals;

        if (searchKeyword.isEmpty()) {
            hospitals = List.of();
        } else {
            hospitals = hospitalRepository
                    .searchApprovedHospitals(searchKeyword);
        }

        model.addAttribute("hospitals", hospitals);
        model.addAttribute("keyword", searchKeyword);

        return "hospital-search";
    }
}
