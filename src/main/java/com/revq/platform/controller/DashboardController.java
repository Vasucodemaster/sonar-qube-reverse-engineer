package com.revq.platform.controller;

import com.revq.platform.config.RevqProperties;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final RevqProperties properties;

    public DashboardController(RevqProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("demoRepoUrl", properties.getDemoRepoUrl());
        return "dashboard";
    }
}
