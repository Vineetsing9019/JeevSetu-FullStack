package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.dto.Dtos.UserDto;
import com.jeevsetu.dto.Forms.LocationForm;
import com.jeevsetu.dto.Forms.PasswordForm;
import com.jeevsetu.dto.Forms.ProfileForm;
import com.jeevsetu.services.AuthService;
import com.jeevsetu.services.CaseMapper;
import com.jeevsetu.services.CurrentUser;

import jakarta.validation.Valid;

// My own profile (needs a login)
@RestController
@RequestMapping("/api/me")
@Tag(name = "My profile", description = "The logged-in user's profile, password and saved place")
public class MeController {

    @Autowired
    private CurrentUser currentUser;

    @Autowired
    private AuthService authService;

    @Autowired
    private CaseMapper mapper;

    @Operation(summary = "My profile")
    @GetMapping
    public UserDto me() {
        return mapper.user(currentUser.get());
    }

    @Operation(summary = "Update my profile")
    @PutMapping
    public UserDto update(@Valid @RequestBody ProfileForm form) {
        return authService.updateProfile(currentUser.get(), form);
    }

    @Operation(summary = "Change my password")
    @PutMapping("/password")
    public Map<String, Object> changePassword(@Valid @RequestBody PasswordForm form) {
        return authService.changePassword(currentUser.get(), form);
    }

    @Operation(summary = "Save my place (for SOS-near-me alerts)")
    @PutMapping("/location")
    public UserDto location(@Valid @RequestBody LocationForm form) {
        return authService.updateLocation(currentUser.get(), form);
    }
}
