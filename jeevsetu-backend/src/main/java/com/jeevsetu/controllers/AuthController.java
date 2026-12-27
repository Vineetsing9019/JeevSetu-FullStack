package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.config.ClientIp;
import com.jeevsetu.dto.Dtos.AuthResponse;
import com.jeevsetu.dto.Forms.EmailForm;
import com.jeevsetu.dto.Forms.LoginForm;
import com.jeevsetu.dto.Forms.RegisterForm;
import com.jeevsetu.dto.Forms.ResendForm;
import com.jeevsetu.dto.Forms.ResetForm;
import com.jeevsetu.dto.Forms.VerifyForm;
import com.jeevsetu.services.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

// /api/auth/** is open to everyone (no token needed)
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "Register, email code, login (JWT) and password reset. No token needed")
@SecurityRequirements()   // public: no token needed
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private ClientIp clientIp;

    @Operation(summary = "Create an account (an email code is sent)")
    @PostMapping("/register")
    public Map<String, Object> register(@Valid @RequestBody RegisterForm form) {
        return authService.register(form);
    }

    @Operation(summary = "Check the email code, returns a JWT")
    @PostMapping("/verify-email")
    public AuthResponse verifyEmail(@Valid @RequestBody VerifyForm form) {
        return authService.verifyEmail(form);
    }

    @Operation(summary = "Send the email code again")
    @PostMapping("/resend-code")
    public Map<String, Object> resendCode(@Valid @RequestBody ResendForm form) {
        return authService.resendCode(form);
    }

    @Operation(summary = "Log in with email and password, returns a JWT")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginForm form, HttpServletRequest request) {
        return authService.login(form, clientIp.of(request));
    }

    @Operation(summary = "Send a password reset code")
    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(@Valid @RequestBody EmailForm form) {
        return authService.forgotPassword(form);
    }

    @Operation(summary = "Set a new password with the reset code")
    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@Valid @RequestBody ResetForm form) {
        return authService.resetPassword(form);
    }
}
