
package com.smartopd.system.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(Principal principal, Model model) {

        boolean loggedIn = principal != null;

        model.addAttribute("loggedIn", loggedIn);

        return "index";
    }
}
