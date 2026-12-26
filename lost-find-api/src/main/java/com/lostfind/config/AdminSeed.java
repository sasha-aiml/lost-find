package com.lostfind.config;

import com.lostfind.service.AuthService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminSeed implements ApplicationRunner {
    private final AuthService authService;

    public AdminSeed(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void run(ApplicationArguments args) {
        authService.seedAdmin();
    }
}
