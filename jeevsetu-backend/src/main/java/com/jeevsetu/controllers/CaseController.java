package com.jeevsetu.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.jeevsetu.dto.Dtos.CaseDetailsDto;
import com.jeevsetu.dto.Dtos.CaseDto;
import com.jeevsetu.dto.Dtos.FlagResultDto;
import com.jeevsetu.dto.Dtos.SentDto;
import com.jeevsetu.dto.Dtos.UpdateDto;
import com.jeevsetu.dto.Forms.AtVetForm;
import com.jeevsetu.dto.Forms.CaseForm;
import com.jeevsetu.dto.Forms.CloseForm;
import com.jeevsetu.dto.Forms.FlagForm;
import com.jeevsetu.dto.Forms.SafeForm;
import com.jeevsetu.dto.Forms.UpdateForm;
import com.jeevsetu.services.CaseService;
import com.jeevsetu.services.CurrentUser;

import jakarta.validation.Valid;

// SOS lists, the case page, sending an SOS and the help steps
@RestController
@Tag(name = "SOS cases", description = "Read SOS (public), send an SOS and the help steps (login needed)")
public class CaseController {

    @Autowired
    private CaseService caseService;

    @Autowired
    private CurrentUser currentUser;

    // ---------- reading (public) ----------

    // page = 0, 1, 2 ... (default 0), size = rows per page (default 50, at most 100)
    @Operation(summary = "List SOS, nearest first when lat/lng are given. One page at a time: page (from 0), size (default 50, max 100)")
    @GetMapping("/api/cases")
    public List<CaseDto> list(@RequestParam(required = false) Double lat,
                              @RequestParam(required = false) Double lng,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) Double radiusKm,
                              @RequestParam(required = false) String animal,
                              @RequestParam(required = false) Integer page,
                              @RequestParam(required = false) Integer size) {
        return caseService.list(currentUser.getOrNull(), lat, lng, status, radiusKm, animal, page, size);
    }

    @Operation(summary = "SOS count per status")
    @GetMapping("/api/cases/counts")
    public Map<String, Long> counts(@RequestParam(required = false) Double lat,
                                    @RequestParam(required = false) Double lng,
                                    @RequestParam(required = false) Double radiusKm) {
        return caseService.counts(currentUser.getOrNull(), lat, lng, radiusKm);
    }

    @Operation(summary = "SOS I reported")
    @GetMapping("/api/cases/my")
    public List<CaseDto> mine() {
        return caseService.mine(currentUser.get());
    }

    @Operation(summary = "SOS I am helping with")
    @GetMapping("/api/cases/helping")
    public List<CaseDto> helping() {
        return caseService.helping(currentUser.get());
    }

    @Operation(summary = "One SOS with its updates and nearest clinics")
    @GetMapping("/api/cases/{id}")
    public CaseDetailsDto details(@PathVariable Long id,
                                       @RequestParam(required = false) Double lat,
                                       @RequestParam(required = false) Double lng) {
        return caseService.details(id, currentUser.getOrNull(), lat, lng);
    }

    @Operation(summary = "Public numbers: need help, being helped, safe, closed")
    @GetMapping("/api/stats")
    public Map<String, Long> stats() {
        return caseService.stats();
    }

    // ---------- sending an SOS (multipart: form fields + optional photo) ----------

    @Operation(summary = "Send an SOS (multipart form, optional photo)")
    @PostMapping("/api/cases")
    @ResponseStatus(HttpStatus.CREATED)
    public SentDto create(@Valid @ModelAttribute CaseForm form,
                                      @RequestParam(value = "photo", required = false) MultipartFile photo) {
        return caseService.create(currentUser.get(), form, photo);
    }

    // ---------- help steps ----------

    @Operation(summary = "I'm going to help (OPEN -> GOING)")
    @PutMapping("/api/cases/{id}/help")
    public CaseDto help(@PathVariable Long id) {
        return caseService.help(id, currentUser.get());
    }

    @Operation(summary = "Helper reached the spot")
    @PutMapping("/api/cases/{id}/reached")
    public CaseDto reached(@PathVariable Long id) {
        return caseService.reached(id, currentUser.get());
    }

    @Operation(summary = "Open again for other helpers (GOING -> OPEN): the helper can't go, or the reporter / admin says the helper did not come")
    @PutMapping("/api/cases/{id}/release")
    public CaseDto release(@PathVariable Long id) {
        return caseService.release(id, currentUser.get());
    }

    @Operation(summary = "Animal taken to a vet (GOING -> AT_VET)")
    @PutMapping("/api/cases/{id}/at-vet")
    public CaseDto atVet(@PathVariable Long id, @Valid @RequestBody AtVetForm form) {
        return caseService.atVet(id, currentUser.get(), form);
    }

    // the body is optional: { "note": "..." }
    @Operation(summary = "Mark the animal safe (-> SAFE)")
    @PutMapping("/api/cases/{id}/safe")
    public CaseDto safe(@PathVariable Long id, @Valid @RequestBody(required = false) SafeForm form) {
        return caseService.safe(id, currentUser.get(), form);
    }

    @Operation(summary = "Reporter closes an open SOS (OPEN -> CLOSED)")
    @PutMapping("/api/cases/{id}/close")
    public CaseDto close(@PathVariable Long id, @Valid @RequestBody CloseForm form) {
        return caseService.close(id, currentUser.get(), form);
    }

    @Operation(summary = "Add an update (text and optional photo)")
    @PostMapping("/api/cases/{id}/updates")
    @ResponseStatus(HttpStatus.CREATED)
    public UpdateDto addUpdate(@PathVariable Long id, @Valid @ModelAttribute UpdateForm form,
                               @RequestParam(value = "photo", required = false) MultipartFile photo) {
        return caseService.addUpdate(id, currentUser.get(), form, photo);
    }

    @Operation(summary = "Delete a timeline update (your own, or any update for the admin)")
    @DeleteMapping("/api/cases/{id}/updates/{updateId}")
    public Map<String, String> deleteUpdate(@PathVariable Long id, @PathVariable Long updateId) {
        return caseService.deleteUpdate(id, updateId, currentUser.get());
    }

    // the body is optional: { "reason": "..." }
    @Operation(summary = "Report an SOS as fake")
    @PostMapping("/api/cases/{id}/flag")
    public FlagResultDto flag(@PathVariable Long id, @Valid @RequestBody(required = false) FlagForm form) {
        return caseService.flag(id, currentUser.get(), form);
    }
}
