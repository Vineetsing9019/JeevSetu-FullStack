package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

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
import com.jeevsetu.services.DirectoryCache;

import jakarta.validation.Valid;

// /api/admin/** : only ROLE_ADMIN can open these (see SecurityConfig)
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Admin only (ROLE_ADMIN): fake-SOS reports, users, clinics and helplines")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private ClinicService clinicService;

    @Autowired
    private CurrentUser currentUser;

    @Autowired
    private DirectoryCache directory;

    @Operation(summary = "Numbers for the admin dashboard")
    @GetMapping("/stats")
    public Map<String, Long> stats() {
        return adminService.stats();
    }

    // ---------- SOS ----------

    // every admin list comes one page at a time: page = 0, 1, 2 ... (default 0), size (default 50, at most 100)
    @Operation(summary = "All SOS, filter by status or removed. Paged: page (from 0), size (default 50, max 100)")
    @GetMapping("/cases")
    public List<CaseDto> cases(@RequestParam(required = false) String status,
                               @RequestParam(required = false) String removed,
                               @RequestParam(required = false) Integer page,
                               @RequestParam(required = false) Integer size) {
        return adminService.cases(currentUser.get(), status, removed, page, size);
    }

    @Operation(summary = "SOS reported as fake, most reports first. Paged: page, size")
    @GetMapping("/cases/flagged")
    public List<CaseDto> flagged(@RequestParam(required = false) Integer page,
                                 @RequestParam(required = false) Integer size) {
        return adminService.flagged(currentUser.get(), page, size);
    }

    @Operation(summary = "Fake reports on one SOS")
    @GetMapping("/cases/{id}/flags")
    public List<FlagDto> flags(@PathVariable Long id) {
        return adminService.flags(id);
    }

    @Operation(summary = "Keep a reported SOS (reports checked)")
    @PutMapping("/cases/{id}/keep")
    public CaseDto keep(@PathVariable Long id) {
        return adminService.keep(id, currentUser.get());
    }

    @Operation(summary = "Remove (hide) an SOS")
    @PutMapping("/cases/{id}/remove")
    public CaseDto remove(@PathVariable Long id, @Valid @RequestBody RemoveForm form) {
        return adminService.remove(id, currentUser.get(), form);
    }

    @Operation(summary = "Restore a removed SOS")
    @PutMapping("/cases/{id}/restore")
    public CaseDto restore(@PathVariable Long id) {
        return adminService.restore(id, currentUser.get());
    }

    // ---------- users ----------

    @Operation(summary = "List users, search by name or email (q). Paged: page, size")
    @GetMapping("/users")
    public List<AdminUserDto> users(@RequestParam(required = false) String q,
                                    @RequestParam(required = false) Integer page,
                                    @RequestParam(required = false) Integer size) {
        return adminService.users(q, page, size);
    }

    @Operation(summary = "Block or unblock a user")
    @PutMapping("/users/{id}/toggle-active")
    public UserDto toggleActive(@PathVariable Long id) {
        return adminService.toggleActive(id, currentUser.get());
    }

    // ---------- clinics ----------

    @Operation(summary = "Add a clinic")
    @PostMapping("/clinics")
    @ResponseStatus(HttpStatus.CREATED)
    public ClinicDto addClinic(@Valid @RequestBody ClinicForm form) {
        ClinicDto saved = clinicService.create(form);
        directory.forgetClinics();      // the change is saved: the list in memory is out of date now
        return saved;
    }

    @Operation(summary = "Edit a clinic")
    @PutMapping("/clinics/{id}")
    public ClinicDto editClinic(@PathVariable Long id, @Valid @RequestBody ClinicForm form) {
        ClinicDto saved = clinicService.update(id, form);
        directory.forgetClinics();
        return saved;
    }

    @Operation(summary = "Delete a clinic")
    @DeleteMapping("/clinics/{id}")
    public Map<String, String> deleteClinic(@PathVariable Long id) {
        Map<String, String> done = clinicService.delete(id);
        directory.forgetClinics();
        return done;
    }

    // ---------- helplines ----------

    @Operation(summary = "Add a helpline")
    @PostMapping("/helplines")
    @ResponseStatus(HttpStatus.CREATED)
    public HelplineDto addHelpline(@Valid @RequestBody HelplineForm form) {
        HelplineDto saved = clinicService.createHelpline(form);
        directory.forgetHelplines();
        return saved;
    }

    @Operation(summary = "Edit a helpline")
    @PutMapping("/helplines/{id}")
    public HelplineDto editHelpline(@PathVariable Long id, @Valid @RequestBody HelplineForm form) {
        HelplineDto saved = clinicService.updateHelpline(id, form);
        directory.forgetHelplines();
        return saved;
    }

    @Operation(summary = "Delete a helpline")
    @DeleteMapping("/helplines/{id}")
    public Map<String, String> deleteHelpline(@PathVariable Long id) {
        Map<String, String> done = clinicService.deleteHelpline(id);
        directory.forgetHelplines();
        return done;
    }
}
