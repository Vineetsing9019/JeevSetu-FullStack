package com.jeevsetu.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Table: helplines (phone numbers like 112, forest department, animal helplines)
@Entity
@Table(name = "helplines")
public class Helpline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 16, columnDefinition = "varchar(16)")
    private HelplineKind kind;

    @Column(length = 40)
    private String city;                // a city, or "All India"

    @Column(length = 16)
    private String phone;

    private boolean demo;               // made-up number: the app shows no Call button

    private boolean sample;             // made by DemoData (also the real 112 / 101): protected on the public demo

    public Helpline() {
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public HelplineKind getKind() { return kind; }
    public void setKind(HelplineKind kind) { this.kind = kind; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public boolean isSample() { return sample; }
    public void setSample(boolean sample) { this.sample = sample; }
}
