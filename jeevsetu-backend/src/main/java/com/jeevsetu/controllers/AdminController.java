package com.jeevsetu.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.dto.Dtos.AdminUserDto;
import com.jeevsetu.dto.Dtos.CaseDto;
import com.jeevsetu.dto.Dtos.ClinicDto;
import com.jeevsetu.dto.Dtos.FlagDto;
import com.jeevsetu.dto.Dtos.HelplineDto;
import com.jeevsetu.dto.Dtos.UserDto;
import com.jeevsetu.dto.Forms.ClinicForm;
import com.jeevsetu.dto.Forms.HelplineForm;
import com.jeevsetu.dto.Forms.RemoveForm;
import com.jeevsetu.services.AdminService;
import com.jeevsetu.services.ClinicService;
import com.jeevsetu.services.CurrentUser;

import jakarta.validation.Valid;

// /api/admin/** : only ROLE_ADMIN can open these (see SecurityConfig)
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private ClinicService clinicService;

    @Autowired
    private CurrentUser currentUser;

    @GetMapping("/stats")
    public Map<String, Long> stats() {
        return adminService.stats();
    }

    // ---------- SOS ----------

    @GetMapping("/cases")
    public List<CaseDto> cases(@RequestParam(required = false) String status,
                               @RequestParam(required = false) String removed) {
        return adminService.cases(currentUser.get(), status, removed);
    }

    @GetMapping("/cases/flagged")
    public List<CaseDto> flagged() {
        return adminService.flagged(currentUser.get());
    }

    @GetMapping("/cases/{id}/flags")
    public List<FlagDto> flags(@PathVariable Long id) {
        return adminService.flags(id);
    }

    @PutMapping("/cases/{id}/keep")
    public CaseDto keep(@PathVariable Long id) {
        return adminService.keep(id, currentUser.get());
    }

    @PutMapping("/cases/{id}/remove")
    public CaseDto remove(@PathVariable Long id, @Valid @RequestBody RemoveForm form) {
        return adminService.remove(id, currentUser.get(), form);
    }

    @PutMapping("/cases/{id}/restore")
    public CaseDto restore(@PathVariable Long id) {
        return adminService.restore(id, currentUser.get());
    }

    // ---------- users ----------

    @GetMapping("/users")
    public List<AdminUserDto> users(@RequestParam(required = false) String q) {
        return adminService.users(q);
    }

    @PutMapping("/users/{id}/toggle-active")
    public UserDto toggleActive(@PathVariable Long id) {
        return adminService.toggleActive(id, currentUser.get());
    }

    // ---------- clinics ----------

    @PostMapping("/clinics")
    @ResponseStatus(HttpStatus.CREATED)
    public ClinicDto addClinic(@Valid @RequestBody ClinicForm form) {
        return clinicService.create(form);
    }

    @PutMapping("/clinics/{id}")
    public ClinicDto editClinic(@PathVariable Long id, @Valid @RequestBody ClinicForm form) {
        return clinicService.update(id, form);
    }

    @DeleteMapping("/clinics/{id}")
    public Map<String, String> deleteClinic(@PathVariable Long id) {
        return clinicService.delete(id);
    }

    // ---------- helplines ----------

    @PostMapping("/helplines")
    @ResponseStatus(HttpStatus.CREATED)
    public HelplineDto addHelpline(@Valid @RequestBody HelplineForm form) {
        return clinicService.createHelpline(form);
    }

    @PutMapping("/helplines/{id}")
    public HelplineDto editHelpline(@PathVariable Long id, @Valid @RequestBody HelplineForm form) {
        return clinicService.updateHelpline(id, form);
    }

    @DeleteMapping("/helplines/{id}")
    public Map<String, String> deleteHelpline(@PathVariable Long id) {
        return clinicService.deleteHelpline(id);
    }
}
