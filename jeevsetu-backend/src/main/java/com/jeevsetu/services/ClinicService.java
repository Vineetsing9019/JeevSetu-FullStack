package com.jeevsetu.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.jeevsetu.dto.Dtos.ClinicDto;
import com.jeevsetu.dto.Dtos.HelplineDto;
import com.jeevsetu.dto.Forms.ClinicForm;
import com.jeevsetu.dto.Forms.HelplineForm;
import com.jeevsetu.models.Clinic;
import com.jeevsetu.models.ClinicType;
import com.jeevsetu.models.Helpline;
import com.jeevsetu.models.HelplineKind;
import com.jeevsetu.models.RescueCase;
import com.jeevsetu.repositories.ClinicRepository;
import com.jeevsetu.repositories.HelplineRepository;
import com.jeevsetu.repositories.RescueCaseRepository;

// Vet clinics and helpline numbers: lists for everyone, add / edit / delete for the admin
@Service
public class ClinicService {

    @Autowired
    private ClinicRepository clinicRepository;

    @Autowired
    private HelplineRepository helplineRepository;

    @Autowired
    private RescueCaseRepository caseRepository;

    @Autowired
    private CaseMapper mapper;

    @Autowired
    private DirectoryCache directory;

    // true only on the public online demo, where anybody can press "Try as Admin"
    @Value("${app.demo.show-code:false}")
    private boolean publicDemo;

    // On the public demo the sample clinics and helplines can't be edited or deleted,
    // so the next visitor sees the same data. Clinics and helplines the admin added there work normally.
    private void stopIfSample(boolean sample) {
        if (publicDemo && sample) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, AdminService.DEMO_PROTECTED);
        }
    }

    // ---------- clinics ----------

    // nearest first when we know where the person is, else A to Z by name
    public List<ClinicDto> list(Double lat, Double lng, String type) {
        CaseService.checkPlace(lat, lng, null);
        ClinicType typeFilter = (type == null || type.isBlank()) ? null : CaseService.parse(ClinicType.class, type);

        List<Clinic> clinics = new ArrayList<>();
        for (Clinic c : directory.clinics()) {             // from memory, see DirectoryCache
            if (typeFilter == null || c.getType() == typeFilter) {
                clinics.add(c);
            }
        }
        if (lat != null) {
            clinics.sort((a, b) -> Double.compare(
                    GeoUtil.distanceKm(lat, lng, a.getLatitude(), a.getLongitude()),
                    GeoUtil.distanceKm(lat, lng, b.getLatitude(), b.getLongitude())));
        } else {
            clinics.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        }

        List<ClinicDto> result = new ArrayList<>();
        for (Clinic c : clinics) {
            result.add(mapper.clinic(c, lat, lng));
        }
        return result;
    }

    public ClinicDto get(Long id, Double lat, Double lng) {
        CaseService.checkPlace(lat, lng, null);
        return mapper.clinic(find(id), lat, lng);
    }

    // every admin change runs in one transaction (all saved, or nothing saved), like the other admin actions
    @Transactional
    public ClinicDto create(ClinicForm form) {
        if (clinicRepository.existsByNameIgnoreCaseAndPhone(form.name(), form.phone())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This clinic is already in the list.");
        }
        Clinic c = new Clinic();
        copy(form, c);
        return mapper.clinic(clinicRepository.save(c), null, null);
    }

    @Transactional
    public ClinicDto update(Long id, ClinicForm form) {
        Clinic c = find(id);
        stopIfSample(c.isDemo());
        copy(form, c);
        return mapper.clinic(clinicRepository.save(c), null, null);
    }

    // SOS that were taken to this clinic keep its name (in clinicOther)
    @Transactional
    public Map<String, String> delete(Long id) {
        Clinic c = find(id);
        stopIfSample(c.isDemo());
        for (RescueCase rc : caseRepository.findByClinicId(id)) {
            rc.setClinicOther(c.getName());
            rc.setClinic(null);
        }
        clinicRepository.delete(c);
        return Map.of("message", "Clinic deleted.");
    }

    private Clinic find(Long id) {
        return clinicRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Clinic not found."));
    }

    private void copy(ClinicForm form, Clinic c) {
        c.setName(form.name());
        c.setType(CaseService.parse(ClinicType.class, form.type()));
        c.setArea(form.area());
        c.setAddress(form.address());
        c.setCity(form.city());
        c.setPhone(form.phone());
        c.setLatitude(form.latitude());
        c.setLongitude(form.longitude());
        c.setOpen24h(form.open24h() != null && form.open24h());
        // demo is not changed here: a new clinic is real (demo = false), an edited sample stays a sample
    }

    // ---------- helplines ----------

    // "All India" numbers first, then the city's own numbers
    public List<HelplineDto> helplines(String city) {
        List<Helpline> list = new ArrayList<>();
        for (Helpline h : directory.helplines()) {         // from memory, see DirectoryCache
            boolean allIndia = "All India".equalsIgnoreCase(h.getCity());
            if (city == null || city.isBlank() || allIndia || h.getCity().equalsIgnoreCase(city.trim())) {
                list.add(h);
            }
        }
        list.sort((a, b) -> {
            int rankA = "All India".equalsIgnoreCase(a.getCity()) ? 0 : 1;
            int rankB = "All India".equalsIgnoreCase(b.getCity()) ? 0 : 1;
            if (rankA != rankB) {
                return rankA - rankB;
            }
            return a.getId().compareTo(b.getId());
        });
        List<HelplineDto> result = new ArrayList<>();
        for (Helpline h : list) {
            result.add(mapper.helpline(h));
        }
        return result;
    }

    @Transactional
    public HelplineDto createHelpline(HelplineForm form) {
        if (helplineRepository.existsByNameIgnoreCaseAndPhone(form.name(), form.phone())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This helpline is already in the list.");
        }
        Helpline h = new Helpline();
        copy(form, h);
        return mapper.helpline(helplineRepository.save(h));
    }

    @Transactional
    public HelplineDto updateHelpline(Long id, HelplineForm form) {
        Helpline h = findHelpline(id);
        stopIfSample(h.isSample());
        copy(form, h);
        return mapper.helpline(helplineRepository.save(h));
    }

    @Transactional
    public Map<String, String> deleteHelpline(Long id) {
        Helpline h = findHelpline(id);
        stopIfSample(h.isSample());
        helplineRepository.delete(h);
        return Map.of("message", "Helpline deleted.");
    }

    private Helpline findHelpline(Long id) {
        return helplineRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Helpline not found."));
    }

    private void copy(HelplineForm form, Helpline h) {
        h.setName(form.name());
        h.setKind(CaseService.parse(HelplineKind.class, form.kind()));
        h.setCity(form.city());
        h.setPhone(form.phone());
        // demo is not changed here: a new helpline is real (demo = false), an edited sample stays a sample
    }
}
