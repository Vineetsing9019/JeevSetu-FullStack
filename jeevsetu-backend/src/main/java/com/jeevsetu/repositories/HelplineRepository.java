package com.jeevsetu.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jeevsetu.models.Helpline;

public interface HelplineRepository extends JpaRepository<Helpline, Long> {

    boolean existsByNameIgnoreCaseAndPhone(String name, String phone);
}
