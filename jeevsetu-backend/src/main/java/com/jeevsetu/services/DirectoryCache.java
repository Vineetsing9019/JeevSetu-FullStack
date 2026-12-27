package com.jeevsetu.services;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import com.jeevsetu.models.Clinic;
import com.jeevsetu.models.Helpline;
import com.jeevsetu.repositories.ClinicRepository;
import com.jeevsetu.repositories.HelplineRepository;

// Clinics and helplines are read on almost every screen but change only when the admin edits them.
// So the two lists are kept in memory (Spring Cache + Caffeine) instead of asking the database every time.
//   @Cacheable  = the first call reads the database and remembers the answer; later calls get the remembered list
//   @CacheEvict = forget the remembered list (called after every admin add / edit / delete)
// As a safety net the lists are also thrown away after 10 minutes (spring.cache.caffeine.spec).
// The lists are shared: read them, never change them (copy first if you need to sort).
// This is its own class because the annotations only work when the method is called from ANOTHER class.
@Component
public class DirectoryCache {

    @Autowired
    private ClinicRepository clinicRepository;

    @Autowired
    private HelplineRepository helplineRepository;

    @Cacheable("clinics")
    public List<Clinic> clinics() {
        return List.copyOf(clinicRepository.findAll());        // copyOf = a list nobody can change
    }

    @Cacheable("helplines")
    public List<Helpline> helplines() {
        return List.copyOf(helplineRepository.findAll());
    }

    @CacheEvict(value = "clinics", allEntries = true)
    public void forgetClinics() {
    }

    @CacheEvict(value = "helplines", allEntries = true)
    public void forgetHelplines() {
    }
}
