package com.jeevsetu.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Table: clinics (vet hospitals, NGOs, shelters and gaushalas shown as "nearest clinics")
@Entity
@Table(name = "clinics")
public class Clinic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 80)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "varchar(10)")
    private ClinicType type;

    @Column(length = 40)
    private String area;

    @Column(length = 200)
    private String address;

    @Column(length = 40)
    private String city;

    @Column(length = 16)
    private String phone;

    private Double latitude;

    private Double longitude;

    private boolean open24h;

    private boolean demo;               // sample clinic with a made-up phone number

    public Clinic() {
    }

    // ---- getters and setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public ClinicType getType() { return type; }
    public void setType(ClinicType type) { this.type = type; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public boolean isOpen24h() { return open24h; }
    public void setOpen24h(boolean open24h) { this.open24h = open24h; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }
}
