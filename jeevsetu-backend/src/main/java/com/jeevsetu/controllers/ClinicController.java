package com.jeevsetu.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.jeevsetu.dto.Dtos.ClinicDto;
import com.jeevsetu.dto.Dtos.HelplineDto;
import com.jeevsetu.services.ClinicService;

// Vet clinics and helplines (public)
@RestController
public class ClinicController {

    @Autowired
    private ClinicService clinicService;

    @GetMapping("/api/clinics")
    public List<ClinicDto> clinics(@RequestParam(required = false) Double lat,
                                   @RequestParam(required = false) Double lng,
                                   @RequestParam(required = false) String type) {
        return clinicService.list(lat, lng, type);
    }

    @GetMapping("/api/clinics/{id}")
    public ClinicDto clinic(@PathVariable Long id,
                            @RequestParam(required = false) Double lat,
                            @RequestParam(required = false) Double lng) {
        return clinicService.get(id, lat, lng);
    }

    @GetMapping("/api/helplines")
    public List<HelplineDto> helplines(@RequestParam(required = false) String city) {
        return clinicService.helplines(city);
    }
}
