package com.jeevsetu.controllers;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.dto.Dtos.AuthResponse;
import com.jeevsetu.dto.Forms.EmailForm;
import com.jeevsetu.dto.Forms.LoginForm;
import com.jeevsetu.dto.Forms.RegisterForm;
import com.jeevsetu.dto.Forms.ResendForm;
import com.jeevsetu.dto.Forms.ResetForm;
import com.jeevsetu.dto.Forms.VerifyForm;
import com.jeevsetu.services.AuthService;

import jakarta.validation.Valid;

// /api/auth/** is open to everyone (no token needed)
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/register")
    public Map<String, Object> register(@Valid @RequestBody RegisterForm form) {
        return authService.register(form);
    }

    @PostMapping("/verify-email")
    public AuthResponse verifyEmail(@Valid @RequestBody VerifyForm form) {
        return authService.verifyEmail(form);
    }

    @PostMapping("/resend-code")
    public Map<String, Object> resendCode(@Valid @RequestBody ResendForm form) {
        return authService.resendCode(form);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginForm form) {
        return authService.login(form);
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(@Valid @RequestBody EmailForm form) {
        return authService.forgotPassword(form);
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@Valid @RequestBody ResetForm form) {
        return authService.resetPassword(form);
    }
}
