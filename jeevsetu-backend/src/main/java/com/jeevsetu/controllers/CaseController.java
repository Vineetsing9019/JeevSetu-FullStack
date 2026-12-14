package com.jeevsetu.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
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

import com.jeevsetu.dto.Dtos.CaseDto;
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
public class CaseController {

    @Autowired
    private CaseService caseService;

    @Autowired
    private CurrentUser currentUser;

    // ---------- reading (public) ----------

    @GetMapping("/api/cases")
    public List<CaseDto> list(@RequestParam(required = false) Double lat,
                              @RequestParam(required = false) Double lng,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) Double radiusKm,
                              @RequestParam(required = false) String animal) {
        return caseService.list(currentUser.getOrNull(), lat, lng, status, radiusKm, animal);
    }

    @GetMapping("/api/cases/counts")
    public Map<String, Long> counts(@RequestParam(required = false) Double lat,
                                    @RequestParam(required = false) Double lng,
                                    @RequestParam(required = false) Double radiusKm) {
        return caseService.counts(currentUser.getOrNull(), lat, lng, radiusKm);
    }

    @GetMapping("/api/cases/my")
    public List<CaseDto> mine() {
        return caseService.mine(currentUser.get());
    }

    @GetMapping("/api/cases/helping")
    public List<CaseDto> helping() {
        return caseService.helping(currentUser.get());
    }

    @GetMapping("/api/cases/{id}")
    public Map<String, Object> details(@PathVariable Long id,
                                       @RequestParam(required = false) Double lat,
                                       @RequestParam(required = false) Double lng) {
        return caseService.details(id, currentUser.getOrNull(), lat, lng);
    }

    @GetMapping("/api/stats")
    public Map<String, Long> stats() {
        return caseService.stats();
    }

    // ---------- sending an SOS (multipart: form fields + optional photo) ----------

    @PostMapping("/api/cases")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(@Valid @ModelAttribute CaseForm form,
                                      @RequestParam(value = "photo", required = false) MultipartFile photo) {
        return caseService.create(currentUser.get(), form, photo);
    }

    // ---------- help steps ----------

    @PutMapping("/api/cases/{id}/help")
    public CaseDto help(@PathVariable Long id) {
        return caseService.help(id, currentUser.get());
    }

    @PutMapping("/api/cases/{id}/reached")
    public CaseDto reached(@PathVariable Long id) {
        return caseService.reached(id, currentUser.get());
    }

    @PutMapping("/api/cases/{id}/release")
    public CaseDto release(@PathVariable Long id) {
        return caseService.release(id, currentUser.get());
    }

    @PutMapping("/api/cases/{id}/at-vet")
    public CaseDto atVet(@PathVariable Long id, @Valid @RequestBody AtVetForm form) {
        return caseService.atVet(id, currentUser.get(), form);
    }

    // the body is optional: { "note": "..." }
    @PutMapping("/api/cases/{id}/safe")
    public CaseDto safe(@PathVariable Long id, @Valid @RequestBody(required = false) SafeForm form) {
        return caseService.safe(id, currentUser.get(), form);
    }

    @PutMapping("/api/cases/{id}/close")
    public CaseDto close(@PathVariable Long id, @Valid @RequestBody CloseForm form) {
        return caseService.close(id, currentUser.get(), form);
    }

    @PostMapping("/api/cases/{id}/updates")
    @ResponseStatus(HttpStatus.CREATED)
    public UpdateDto addUpdate(@PathVariable Long id, @Valid @ModelAttribute UpdateForm form,
                               @RequestParam(value = "photo", required = false) MultipartFile photo) {
        return caseService.addUpdate(id, currentUser.get(), form, photo);
    }

    // the body is optional: { "reason": "..." }
    @PostMapping("/api/cases/{id}/flag")
    public Map<String, Object> flag(@PathVariable Long id, @Valid @RequestBody(required = false) FlagForm form) {
        return caseService.flag(id, currentUser.get(), form);
    }
}
