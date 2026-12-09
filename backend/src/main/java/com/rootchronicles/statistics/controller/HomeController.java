package com.rootchronicles.statistics.controller;

import com.rootchronicles.statistics.dto.HomeResponse;
import com.rootchronicles.statistics.service.HomeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {
    private final HomeService home;

    public HomeController(HomeService home) {
        this.home = home;
    }

    @GetMapping("/api/v1/home")
    public HomeResponse home() {
        return home.home();
    }
}
